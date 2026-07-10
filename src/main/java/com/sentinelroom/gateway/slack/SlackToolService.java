package com.sentinelroom.gateway.slack;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * slack.thread.post / slack.approval.request 실구현. 기존 SlackNotificationService와 같은
 * Incoming Webhook을 재사용한다. Webhook은 생성 시 고정된 채널에만 게시할 수 있어 {@code channel}
 * 파라미터는 요청 의도를 감사 로그에 남기는 용도일 뿐 실제 라우팅에는 쓰이지 않는다 — 응답에 명시한다.
 * Interactive 버튼/실제 승인 콜백은 ngrok 등 외부 인프라가 필요해 스코프 밖(일반 텍스트 게시까지만 지원).
 */
@Service
public class SlackToolService {

    private final RestClient restClient;
    private final String webhookUrl;

    public SlackToolService(@Value("${sentinel.slack.webhook-url:}") String webhookUrl) {
        this.webhookUrl = webhookUrl;
        this.restClient = RestClient.builder().build();
    }

    public Map<String, Object> postThread(Map<String, Object> params) {
        String channel = requireString(params, "channel");
        String message = requireString(params, "message");

        boolean posted = postToWebhook(message);
        return Map.of(
                "tool", "slack.thread.post",
                "mock", false,
                "channelRequested", channel,
                "posted", posted,
                "note", "Incoming Webhook은 생성 시 고정된 채널에만 게시되므로 channelRequested와 실제 게시 채널이 다를 수 있습니다"
        );
    }

    public Map<String, Object> approvalRequest(Map<String, Object> params) {
        String channel = requireString(params, "channel");
        String message = requireString(params, "message");
        String approvalType = requireString(params, "approvalType");

        String text = "*[승인 요청: %s]*\n%s\n_이 게시물은 텍스트 알림일 뿐이며, 실제 Interactive 승인 버튼/콜백은 아직 구현되어 있지 않습니다(ngrok 등 외부 콜백 인프라 필요, 스코프 밖). 승인 토큰 검증은 MVP4에서 구현되며 그 전까지 운영 조치는 항상 거부됩니다._"
                .formatted(approvalType, message);

        boolean posted = postToWebhook(text);
        return Map.of(
                "tool", "slack.approval.request",
                "mock", false,
                "channelRequested", channel,
                "approvalType", approvalType,
                "posted", posted,
                "note", "텍스트 알림만 지원 — 실제 승인/거부 액션은 이 tool로 처리되지 않음"
        );
    }

    /**
     * MCP tool 경유가 아니라, Gateway 내부(예: 승인 흐름 알림/결과 보고)에서 직접 텍스트를 게시할 때 쓴다.
     */
    public boolean postText(String text) {
        return postToWebhook(text);
    }

    private boolean postToWebhook(String text) {
        if (!StringUtils.hasText(webhookUrl)) {
            throw new IllegalStateException("SENTINEL_SLACK_WEBHOOK_URL이 설정되지 않았습니다");
        }
        restClient.post()
                .uri(webhookUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", text))
                .retrieve()
                .toBodilessEntity();
        return true;
    }

    private String requireString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("필수 파라미터 누락: " + key);
        }
        return value.toString();
    }
}
