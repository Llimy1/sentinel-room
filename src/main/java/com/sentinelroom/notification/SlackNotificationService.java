package com.sentinelroom.notification;

import com.sentinelroom.incident.persistence.entity.IncidentEventEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@Slf4j
@Service
public class SlackNotificationService {

    private final RestClient restClient;
    private final String webhookUrl;

    public SlackNotificationService(@Value("${sentinel.slack.webhook-url:}") String webhookUrl) {
        this.webhookUrl = webhookUrl;
        this.restClient = RestClient.builder().build();
    }

    public void notifyIncident(IncidentEventEntity incident) {
        if (!StringUtils.hasText(webhookUrl)) {
            log.warn("SENTINEL_SLACK_WEBHOOK_URL이 설정되지 않아 Slack 알림을 건너뜁니다 (incidentId={})", incident.getId());
            return;
        }

        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("text", buildMessageText(incident)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            log.warn("Slack 알림 전송 실패 (incidentId={})", incident.getId(), exception);
        }
    }

    private String buildMessageText(IncidentEventEntity incident) {
        return ":rotating_light: *[%s] %s (%s) 장애 발생*\n".formatted(
                incident.getSeverity(), incident.getServiceName(), incident.getEnvironment())
                + "*Endpoint:* `%s %s` (%d)\n".formatted(
                        incident.getHttpMethod(), incident.getEndpoint(), incident.getStatusCode())
                + "*Error:* %s\n".formatted(incident.getErrorMessage())
                + "*Trace ID:* `%s`\n".formatted(incident.getTraceId())
                + "*Commit:* `%s`\n".formatted(orUnknown(incident.getCommitHash()))
                + "*Incident ID:* `%s`".formatted(incident.getId());
    }

    private String orUnknown(String value) {
        return StringUtils.hasText(value) ? value : "unknown";
    }
}
