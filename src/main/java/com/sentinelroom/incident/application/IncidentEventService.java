package com.sentinelroom.incident.application;

import com.sentinelroom.incident.api.dto.IncidentEventResponse;
import com.sentinelroom.incident.persistence.entity.IncidentEventEntity;
import com.sentinelroom.incident.persistence.entity.IncidentSeverity;
import com.sentinelroom.incident.persistence.repository.IncidentEventRepository;
import com.sentinelroom.notification.SlackNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class IncidentEventService {

    private final IncidentEventRepository incidentEventRepository;
    private final SlackNotificationService slackNotificationService;
    private final Environment environment;
    private final String serviceName;
    private final String commitHash;
    private final String deploymentVersion;

    public IncidentEventService(
            IncidentEventRepository incidentEventRepository,
            SlackNotificationService slackNotificationService,
            Environment environment,
            @Value("${spring.application.name}") String serviceName,
            @Value("${sentinel.commit-hash:}") String commitHash,
            @Value("${sentinel.deployment-version:}") String deploymentVersion
    ) {
        this.incidentEventRepository = incidentEventRepository;
        this.slackNotificationService = slackNotificationService;
        this.environment = environment;
        this.serviceName = serviceName;
        this.commitHash = commitHash;
        this.deploymentVersion = deploymentVersion;
    }

    @Transactional
    public IncidentEventEntity captureFromException(HttpServletRequest request, Throwable exception, int statusCode) {
        IncidentEventEntity entity = IncidentEventEntity.capture(
                serviceName,
                activeEnvironment(),
                request.getRequestURI(),
                request.getMethod(),
                statusCode,
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                exception.getMessage(),
                stackTraceOf(exception),
                Instant.now(),
                blankToNull(commitHash),
                blankToNull(deploymentVersion),
                severityFor(statusCode)
        );

        IncidentEventEntity saved = incidentEventRepository.save(entity);
        slackNotificationService.notifyIncident(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<IncidentEventResponse> findAll() {
        return incidentEventRepository.findAllByOrderByOccurredAtDesc().stream()
                .map(IncidentEventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentEventResponse findById(UUID incidentId) {
        return incidentEventRepository.findById(incidentId)
                .map(IncidentEventResponse::from)
                .orElseThrow(() -> new ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND,
                        "Incident를 찾을 수 없습니다: " + incidentId
                ));
    }

    private String activeEnvironment() {
        String[] activeProfiles = environment.getActiveProfiles();
        return activeProfiles.length > 0 ? activeProfiles[0] : "default";
    }

    private IncidentSeverity severityFor(int statusCode) {
        if (statusCode >= 500) {
            return IncidentSeverity.HIGH;
        }
        if (statusCode >= 400) {
            return IncidentSeverity.MEDIUM;
        }
        return IncidentSeverity.LOW;
    }

    private String stackTraceOf(Throwable exception) {
        StringWriter stringWriter = new StringWriter();
        exception.printStackTrace(new PrintWriter(stringWriter));
        return stringWriter.toString();
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }
}
