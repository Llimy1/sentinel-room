package com.sentinelroom.gateway.approval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinelroom.gateway.audit.AuditLogService;
import com.sentinelroom.gateway.audit.AuditResultStatus;
import com.sentinelroom.gateway.mcp.McpToolExecutor;
import com.sentinelroom.gateway.slack.SlackToolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * MVP4 승인 흐름. Slack Interactive 버튼(ngrok 등 외부 콜백 인프라)은 스코프 밖이라, 승인은
 * {@code POST /mcp/approve}에 토큰을 직접 제출하는 API 방식으로 받는다 — 사람이 Slack에 게시된
 * 토큰을 보고 curl/API로 제출한다. EC2 등 실제 공인 도메인에 배포되면 이 API를 그대로 Slack
 * Interactive 콜백 대상으로 바꿀 수 있다(코드 구조상 승인 "제출 방식"만 교체하면 됨).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);

    private final ApprovalRequestRepository approvalRequestRepository;
    private final AuditLogService auditLogService;
    private final McpToolExecutor mcpToolExecutor;
    private final SlackToolService slackToolService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ApprovalRequestEntity requestApproval(
            UUID incidentId, String agentId, String agentRole, String toolName, Map<String, Object> params
    ) {
        String token = UUID.randomUUID().toString();
        Instant now = Instant.now();

        ApprovalRequestEntity entity = approvalRequestRepository.save(ApprovalRequestEntity.request(
                token, incidentId, agentId, agentRole, toolName, writeParamsAsJson(params), now, now.plus(TOKEN_TTL)
        ));

        notifySlack(("*[승인 필요]* incidentId=`%s` agent=`%s`(%s) tool=`%s`\n"
                + "토큰: `%s`\n만료: `%s`\n\n승인하려면:\n"
                + "```curl -X POST http://localhost:8081/mcp/approve -H 'Content-Type: application/json' -d '{\"token\":\"%s\"}'```")
                .formatted(incidentId, agentId, agentRole, toolName, token, entity.getExpiresAt(), token));

        return entity;
    }

    @Transactional
    public Map<String, Object> approve(String token) {
        ApprovalRequestEntity entity = approvalRequestRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 승인 토큰입니다: " + token));

        Instant now = Instant.now();
        if (entity.getStatus() == ApprovalStatus.EXECUTED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "이미 실행된 승인 요청입니다: " + token);
        }
        if (entity.isExpired(now)) {
            entity.markExpired();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "만료된 승인 요청입니다: " + token);
        }

        Map<String, Object> params = readParamsFromJson(entity.getParamsJson());
        Instant requestTime = Instant.now();
        long startNanos = System.nanoTime();

        try {
            Map<String, Object> result = mcpToolExecutor.execute(entity.getToolName(), params);
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            entity.markExecuted(now);

            auditLogService.record(
                    entity.getIncidentId(), entity.getAgentId(), entity.getAgentRole(), entity.getToolName(),
                    requestTime, summarize(params), AuditResultStatus.ALLOWED, null, entity.getId().toString(), durationMs
            );

            notifySlack("*[승인 실행 완료]* incidentId=`%s` tool=`%s`\n결과: %s"
                    .formatted(entity.getIncidentId(), entity.getToolName(), result));

            return Map.of("status", "EXECUTED", "approvalId", entity.getId().toString(), "result", result);
        } catch (RuntimeException exception) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            auditLogService.record(
                    entity.getIncidentId(), entity.getAgentId(), entity.getAgentRole(), entity.getToolName(),
                    requestTime, summarize(params), AuditResultStatus.ERROR, exception.getMessage(),
                    entity.getId().toString(), durationMs
            );

            notifySlack("*[승인 실행 실패]* incidentId=`%s` tool=`%s`\n에러: %s"
                    .formatted(entity.getIncidentId(), entity.getToolName(), exception.getMessage()));

            throw exception;
        }
    }

    private void notifySlack(String text) {
        try {
            slackToolService.postText(text);
        } catch (RuntimeException exception) {
            log.warn("승인 흐름 Slack 알림 전송 실패 (계속 진행)", exception);
        }
    }

    private String writeParamsAsJson(Map<String, Object> params) {
        try {
            return objectMapper.writeValueAsString(params == null ? Map.of() : params);
        } catch (Exception exception) {
            throw new IllegalStateException("승인 파라미터 직렬화 실패", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readParamsFromJson(String json) {
        try {
            return json == null ? Map.of() : objectMapper.readValue(json, Map.class);
        } catch (Exception exception) {
            throw new IllegalStateException("승인 파라미터 역직렬화 실패", exception);
        }
    }

    private String summarize(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return null;
        }
        String summary = params.toString();
        return summary.length() > 500 ? summary.substring(0, 500) : summary;
    }
}
