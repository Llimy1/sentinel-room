package com.sentinelroom.gateway.application;

import com.sentinelroom.gateway.api.dto.McpInvokeRequest;
import com.sentinelroom.gateway.api.dto.McpInvokeResponse;
import com.sentinelroom.gateway.approval.ApprovalRequestEntity;
import com.sentinelroom.gateway.approval.ApprovalService;
import com.sentinelroom.gateway.audit.AuditLogService;
import com.sentinelroom.gateway.audit.AuditResultStatus;
import com.sentinelroom.gateway.mcp.McpToolExecutor;
import com.sentinelroom.gateway.policy.AgentPolicy;
import com.sentinelroom.gateway.policy.AgentPolicyRegistry;
import com.sentinelroom.incident.persistence.repository.IncidentEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * MCP Gateway 핵심 로직 — [[MCP 에이전트 정책 프롬프트]]의 검사 순서를 그대로 구현:
 * agentId/incidentId/toolName 확인 → policy 조회 → deniedTools 차단 → allowedTools 미포함 차단 →
 * approvalRequiredTools면 {@link com.sentinelroom.gateway.approval.ApprovalService}로 승인 토큰 발급
 * (실행은 안 함, {@code POST /mcp/approve}로 별도 제출해야 실행됨) → environmentScope 확인 → 실행 → audit log 저장.
 */
@Service
@RequiredArgsConstructor
public class McpGatewayService {

    private static final String UNKNOWN_AGENT_ROLE = "unknown";

    private final AgentPolicyRegistry agentPolicyRegistry;
    private final AuditLogService auditLogService;
    private final McpToolExecutor mcpToolExecutor;
    private final IncidentEventRepository incidentEventRepository;
    private final Environment environment;
    private final ApprovalService approvalService;

    public McpInvokeResponse invoke(McpInvokeRequest request) {
        verifyIncidentExists(request.incidentId());

        Instant requestTime = Instant.now();
        long startNanos = System.nanoTime();

        AgentPolicy policy = agentPolicyRegistry.findByAgentId(request.agentId());
        if (policy == null) {
            return decide(request, requestTime, startNanos, UNKNOWN_AGENT_ROLE, AuditResultStatus.DENIED,
                    "등록되지 않은 agentId입니다: " + request.agentId(), null);
        }

        if (policy.deniedTools().contains(request.toolName())) {
            return decide(request, requestTime, startNanos, policy.role(), AuditResultStatus.DENIED,
                    "명시적으로 금지된 tool입니다: " + request.toolName(), null);
        }

        // approvalRequiredTools는 allowedTools와 별개 목록으로 정의된다(예: Remediation Agent).
        // "허용 안 됨" 차단보다 먼저 검사해야 승인 필요 tool이 항상 DENIED로 묻혀버리지 않는다.
        if (policy.approvalRequiredTools().contains(request.toolName())) {
            return requestApproval(request, requestTime, startNanos, policy.role());
        }

        if (!policy.allowedTools().contains(request.toolName())) {
            return decide(request, requestTime, startNanos, policy.role(), AuditResultStatus.DENIED,
                    "이 agent에게 허용되지 않은 tool입니다: " + request.toolName(), null);
        }

        if (policy.environmentScope() != null && !policy.environmentScope().equals(activeEnvironment())) {
            return decide(request, requestTime, startNanos, policy.role(), AuditResultStatus.DENIED,
                    "environmentScope 불일치: 이 agent는 '" + policy.environmentScope() + "' 환경에서만 허용됩니다.", null);
        }

        try {
            Map<String, Object> result = mcpToolExecutor.execute(request.toolName(), request.params());
            return decide(request, requestTime, startNanos, policy.role(), AuditResultStatus.ALLOWED, null, result);
        } catch (RuntimeException exception) {
            recordError(request, requestTime, startNanos, policy.role(), exception);
            throw exception;
        }
    }

    private McpInvokeResponse requestApproval(
            McpInvokeRequest request,
            Instant requestTime,
            long startNanos,
            String agentRole
    ) {
        ApprovalRequestEntity approval = approvalService.requestApproval(
                request.incidentId(), request.agentId(), agentRole, request.toolName(), request.params());

        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        auditLogService.record(
                request.incidentId(), request.agentId(), agentRole, request.toolName(),
                requestTime, summarize(request.params()), AuditResultStatus.APPROVAL_REQUIRED,
                "승인이 필요한 조치입니다. Slack에 게시된 토큰으로 POST /mcp/approve를 호출하면 실행됩니다.",
                approval.getId().toString(), durationMs
        );

        // 승인 토큰은 절대 이 응답에 담지 않는다 — 이 응답은 요청자(agent) 본인에게 그대로 돌아가므로,
        // 여기 토큰을 담으면 agent가 스스로 받은 토큰으로 곧장 POST /mcp/approve를 호출해 자기 요청을
        // 자기가 승인하는 자가승인(self-approval)이 가능해져 승인 흐름 자체가 무력화된다. 토큰은
        // ApprovalService가 Slack으로만 게시하고, 사람이 그걸 보고 별도로 제출해야 한다.
        return new McpInvokeResponse(
                AuditResultStatus.APPROVAL_REQUIRED.name(),
                "승인이 필요한 조치입니다. Slack에 게시된 토큰을 사람이 확인해 POST /mcp/approve로 제출해야 실행됩니다.",
                Map.of("approvalId", approval.getId().toString(), "expiresAt", approval.getExpiresAt().toString())
        );
    }

    private void recordError(
            McpInvokeRequest request,
            Instant requestTime,
            long startNanos,
            String agentRole,
            RuntimeException exception
    ) {
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        auditLogService.record(
                request.incidentId(),
                request.agentId(),
                agentRole,
                request.toolName(),
                requestTime,
                summarize(request.params()),
                AuditResultStatus.ERROR,
                exception.getMessage(),
                null,
                durationMs
        );
    }

    private void verifyIncidentExists(UUID incidentId) {
        if (!incidentEventRepository.existsById(incidentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident를 찾을 수 없습니다: " + incidentId);
        }
    }

    private McpInvokeResponse decide(
            McpInvokeRequest request,
            Instant requestTime,
            long startNanos,
            String agentRole,
            AuditResultStatus status,
            String message,
            Map<String, Object> result
    ) {
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        auditLogService.record(
                request.incidentId(),
                request.agentId(),
                agentRole,
                request.toolName(),
                requestTime,
                summarize(request.params()),
                status,
                message,
                null,
                durationMs
        );
        return new McpInvokeResponse(status.name(), message, result);
    }

    private String activeEnvironment() {
        String[] activeProfiles = environment.getActiveProfiles();
        return activeProfiles.length > 0 ? activeProfiles[0] : "default";
    }

    private String summarize(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return null;
        }
        String summary = params.toString();
        return summary.length() > 500 ? summary.substring(0, 500) : summary;
    }
}
