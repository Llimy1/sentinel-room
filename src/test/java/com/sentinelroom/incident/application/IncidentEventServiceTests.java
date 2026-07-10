package com.sentinelroom.incident.application;

import com.sentinelroom.incident.persistence.entity.IncidentEventEntity;
import com.sentinelroom.incident.persistence.entity.IncidentSeverity;
import com.sentinelroom.incident.persistence.repository.IncidentEventRepository;
import com.sentinelroom.notification.SlackNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class IncidentEventServiceTests {

    @Mock
    private IncidentEventRepository incidentEventRepository;

    @Mock
    private SlackNotificationService slackNotificationService;

    @Mock
    private Environment environment;

    @Mock
    private HttpServletRequest request;

    private IncidentEventService incidentEventService;

    @BeforeEach
    void setUp() {
        incidentEventService = new IncidentEventService(
                incidentEventRepository, slackNotificationService, environment,
                "sentinel-room", "abc123", "v1.0.0"
        );
    }

    @ParameterizedTest(name = "statusCode={0} -> severity={1}")
    @DisplayName("statusCode에 따라 severity를 규칙 기반으로 판정한다")
    @CsvSource({
            "500,HIGH",
            "503,HIGH",
            "400,MEDIUM",
            "404,MEDIUM",
            "200,LOW"
    })
    void assignsSeverityByStatusCode(int statusCode, IncidentSeverity expected) {
        given(request.getRequestURI()).willReturn("/demo/trigger-error");
        given(request.getMethod()).willReturn("GET");
        given(environment.getActiveProfiles()).willReturn(new String[]{"local"});
        given(incidentEventRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        IncidentEventEntity captured = incidentEventService.captureFromException(
                request, new IllegalStateException("boom"), statusCode
        );

        assertThat(captured.getSeverity()).isEqualTo(expected);
    }

    @Test
    @DisplayName("예외를 캡처하면 저장 후 Slack 알림을 호출한다")
    void notifiesSlackAfterSaving() {
        given(request.getRequestURI()).willReturn("/demo/trigger-error");
        given(request.getMethod()).willReturn("GET");
        given(environment.getActiveProfiles()).willReturn(new String[]{"local"});
        given(incidentEventRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        IncidentEventEntity captured = incidentEventService.captureFromException(
                request, new IllegalStateException("boom"), 500
        );

        then(incidentEventRepository).should().save(any());
        then(slackNotificationService).should().notifyIncident(captured);
        assertThat(captured.getServiceName()).isEqualTo("sentinel-room");
        assertThat(captured.getEnvironment()).isEqualTo("local");
        assertThat(captured.getCommitHash()).isEqualTo("abc123");
    }

    @Test
    @DisplayName("활성 프로필이 없으면 environment는 default로 기록된다")
    void fallsBackToDefaultEnvironmentWhenNoActiveProfile() {
        given(request.getRequestURI()).willReturn("/demo/trigger-error");
        given(request.getMethod()).willReturn("GET");
        given(environment.getActiveProfiles()).willReturn(new String[0]);
        given(incidentEventRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        IncidentEventEntity captured = incidentEventService.captureFromException(
                request, new IllegalStateException("boom"), 500
        );

        assertThat(captured.getEnvironment()).isEqualTo("default");
    }

    @Test
    @DisplayName("존재하지 않는 Incident를 조회하면 404 예외를 던진다")
    void throwsNotFoundWhenIncidentMissing() {
        given(incidentEventRepository.findById(any())).willReturn(java.util.Optional.empty());

        Throwable thrown = catchThrowable(() -> incidentEventService.findById(java.util.UUID.randomUUID()));

        assertThat(thrown).isInstanceOf(ResponseStatusException.class);
    }
}
