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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class McpGatewayServiceTests {

    @Mock
    private AgentPolicyRegistry agentPolicyRegistry;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private McpToolExecutor mcpToolExecutor;

    @Mock
    private IncidentEventRepository incidentEventRepository;

    @Mock
    private Environment environment;

    @Mock
    private ApprovalService approvalService;

    @InjectMocks
    private McpGatewayService gatewayService;

    private final UUID incidentId = UUID.randomUUID();

    @Test
    @DisplayName("정책이 허용한 tool은 실행하고 ALLOWED를 반환한다")
    void allowsToolWhenPermittedByPolicy() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("log-investigator")).willReturn(logInvestigatorPolicy());
        given(mcpToolExecutor.execute(eq("cloudwatch.logs.search"), any()))
                .willReturn(Map.of("mock", true));

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest("log-investigator", incidentId, "cloudwatch.logs.search", Map.of())
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.ALLOWED.name());
        assertThat(response.result()).containsEntry("mock", true);
        then(auditLogService).should().record(
                eq(incidentId), eq("log-investigator"), eq("Log Investigator"), eq("cloudwatch.logs.search"),
                any(), isNull(), eq(AuditResultStatus.ALLOWED), isNull(), isNull(), anyLong()
        );
    }

    @Test
    @DisplayName("명시적으로 금지된 tool은 DENIED로 차단한다")
    void deniesExplicitlyDeniedTool() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("log-investigator")).willReturn(logInvestigatorPolicy());

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest("log-investigator", incidentId, "db.query.write", Map.of())
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.DENIED.name());
        then(mcpToolExecutor).should(org.mockito.Mockito.never()).execute(anyString(), any());
    }

    @Test
    @DisplayName("allowedTools에 없는 tool은 DENIED로 차단한다")
    void deniesToolNotInAllowedList() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("log-investigator")).willReturn(logInvestigatorPolicy());

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest("log-investigator", incidentId, "k8s.pods.list", Map.of())
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.DENIED.name());
    }

    @Test
    @DisplayName("approvalRequiredTools는 allowedTools에 없어도 DENIED가 아니라 APPROVAL_REQUIRED여야 한다")
    void requiresApprovalEvenWhenNotInAllowedTools() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("remediation-agent")).willReturn(remediationAgentPolicy());
        Instant now = Instant.now();
        UUID approvalId = UUID.randomUUID();
        ApprovalRequestEntity approval = org.mockito.Mockito.mock(ApprovalRequestEntity.class);
        given(approval.getId()).willReturn(approvalId);
        given(approval.getExpiresAt()).willReturn(now.plusSeconds(1800));
        given(approvalService.requestApproval(eq(incidentId), eq("remediation-agent"), eq("Remediation Agent"),
                eq("k8s.deployments.request_rollout_restart"), any()))
                .willReturn(approval);

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest(
                        "remediation-agent", incidentId, "k8s.deployments.request_rollout_restart", Map.of()
                )
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.APPROVAL_REQUIRED.name());
        assertThat(response.result()).containsEntry("approvalId", approvalId.toString());
        assertThat(response.result()).doesNotContainKey("approvalToken");
        then(mcpToolExecutor).should(org.mockito.Mockito.never()).execute(anyString(), any());
    }

    @Test
    @DisplayName("등록되지 않은 agentId는 DENIED로 차단한다")
    void deniesUnknownAgentId() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("ghost-agent")).willReturn(null);

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest("ghost-agent", incidentId, "cloudwatch.logs.search", Map.of())
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.DENIED.name());
    }

    @Test
    @DisplayName("environmentScope이 활성 프로필과 다르면 DENIED로 차단한다")
    void deniesWhenEnvironmentScopeMismatches() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("patch-writer")).willReturn(patchWriterPolicy());
        given(environment.getActiveProfiles()).willReturn(new String[]{"prod"});

        McpInvokeResponse response = gatewayService.invoke(
                new McpInvokeRequest("patch-writer", incidentId, "repo.file.write", Map.of())
        );

        assertThat(response.status()).isEqualTo(AuditResultStatus.DENIED.name());
        assertThat(response.message()).contains("environmentScope");
    }

    @Test
    @DisplayName("tool 실행이 실패하면 ERROR로 audit log에 남기고 예외를 다시 던진다")
    void recordsErrorAndRethrowsWhenToolExecutionFails() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(true);
        given(agentPolicyRegistry.findByAgentId("log-investigator")).willReturn(logInvestigatorPolicy());
        given(mcpToolExecutor.execute(eq("cloudwatch.logs.search"), any()))
                .willThrow(new IllegalArgumentException("필수 파라미터 누락: logGroupName"));

        Throwable thrown = catchThrowable(() -> gatewayService.invoke(
                new McpInvokeRequest("log-investigator", incidentId, "cloudwatch.logs.search", Map.of())
        ));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        then(auditLogService).should().record(
                eq(incidentId), eq("log-investigator"), eq("Log Investigator"), eq("cloudwatch.logs.search"),
                any(), isNull(), eq(AuditResultStatus.ERROR), eq("필수 파라미터 누락: logGroupName"), isNull(), anyLong()
        );
    }

    @Test
    @DisplayName("존재하지 않는 incidentId는 404 ResponseStatusException을 던진다")
    void throwsNotFoundWhenIncidentMissing() {
        given(incidentEventRepository.existsById(incidentId)).willReturn(false);

        Throwable thrown = catchThrowable(() -> gatewayService.invoke(
                new McpInvokeRequest("log-investigator", incidentId, "cloudwatch.logs.search", Map.of())
        ));

        assertThat(thrown).isInstanceOf(ResponseStatusException.class);
        then(auditLogService).shouldHaveNoInteractions();
    }

    private AgentPolicy logInvestigatorPolicy() {
        return new AgentPolicy(
                "log-investigator",
                "Log Investigator",
                Set.of("incident.read", "cloudwatch.logs.search", "cloudwatch.logs.get_trace"),
                Set.of("db.query.write"),
                Set.of(),
                true,
                null
        );
    }

    private AgentPolicy remediationAgentPolicy() {
        return new AgentPolicy(
                "remediation-agent",
                "Remediation Agent",
                Set.of("k8s.deployments.get_status"),
                Set.of("db.query.write"),
                Set.of("k8s.deployments.request_rollout_restart", "k8s.deployments.request_rollback"),
                false,
                null
        );
    }

    private AgentPolicy patchWriterPolicy() {
        return new AgentPolicy(
                "patch-writer",
                "Patch Writer",
                Set.of("repo.file.read", "repo.file.write", "git.diff"),
                Set.of("db.query.write"),
                Set.of(),
                false,
                "local"
        );
    }
}
