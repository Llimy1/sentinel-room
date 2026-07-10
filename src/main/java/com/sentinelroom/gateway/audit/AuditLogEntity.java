package com.sentinelroom.gateway.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "audit_log")
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @UuidGenerator
    private UUID id;

    @Column(name = "incident_id", nullable = false)
    private UUID incidentId;

    @Column(name = "agent_id", nullable = false, length = 100)
    private String agentId;

    @Column(name = "agent_role", nullable = false, length = 100)
    private String agentRole;

    @Column(name = "tool_name", nullable = false, length = 200)
    private String toolName;

    @Column(name = "request_time", nullable = false)
    private Instant requestTime;

    @Column(name = "request_params_summary", columnDefinition = "text")
    private String requestParamsSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", nullable = false, length = 20)
    private AuditResultStatus resultStatus;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "approval_id", length = 100)
    private String approvalId;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Builder(access = AccessLevel.PRIVATE)
    private AuditLogEntity(
            UUID incidentId,
            String agentId,
            String agentRole,
            String toolName,
            Instant requestTime,
            String requestParamsSummary,
            AuditResultStatus resultStatus,
            String errorMessage,
            String approvalId,
            long durationMs
    ) {
        this.incidentId = incidentId;
        this.agentId = agentId;
        this.agentRole = agentRole;
        this.toolName = toolName;
        this.requestTime = requestTime;
        this.requestParamsSummary = requestParamsSummary;
        this.resultStatus = resultStatus;
        this.errorMessage = errorMessage;
        this.approvalId = approvalId;
        this.durationMs = durationMs;
    }

    public static AuditLogEntity record(
            UUID incidentId,
            String agentId,
            String agentRole,
            String toolName,
            Instant requestTime,
            String requestParamsSummary,
            AuditResultStatus resultStatus,
            String errorMessage,
            String approvalId,
            long durationMs
    ) {
        return AuditLogEntity.builder()
                .incidentId(incidentId)
                .agentId(agentId)
                .agentRole(agentRole)
                .toolName(toolName)
                .requestTime(requestTime)
                .requestParamsSummary(requestParamsSummary)
                .resultStatus(resultStatus)
                .errorMessage(errorMessage)
                .approvalId(approvalId)
                .durationMs(durationMs)
                .build();
    }
}
