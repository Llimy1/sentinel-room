package com.sentinelroom.gateway.approval;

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
@Table(name = "approval_request")
public class ApprovalRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, unique = true, length = 200)
    private String token;

    @Column(name = "incident_id", nullable = false)
    private UUID incidentId;

    @Column(name = "agent_id", nullable = false, length = 100)
    private String agentId;

    @Column(name = "agent_role", nullable = false, length = 100)
    private String agentRole;

    @Column(name = "tool_name", nullable = false, length = 200)
    private String toolName;

    @Column(name = "params_json", columnDefinition = "text")
    private String paramsJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApprovalStatus status;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private ApprovalRequestEntity(
            String token,
            UUID incidentId,
            String agentId,
            String agentRole,
            String toolName,
            String paramsJson,
            Instant requestedAt,
            Instant expiresAt
    ) {
        this.token = token;
        this.incidentId = incidentId;
        this.agentId = agentId;
        this.agentRole = agentRole;
        this.toolName = toolName;
        this.paramsJson = paramsJson;
        this.status = ApprovalStatus.PENDING;
        this.requestedAt = requestedAt;
        this.expiresAt = expiresAt;
    }

    public static ApprovalRequestEntity request(
            String token,
            UUID incidentId,
            String agentId,
            String agentRole,
            String toolName,
            String paramsJson,
            Instant requestedAt,
            Instant expiresAt
    ) {
        return ApprovalRequestEntity.builder()
                .token(token)
                .incidentId(incidentId)
                .agentId(agentId)
                .agentRole(agentRole)
                .toolName(toolName)
                .paramsJson(paramsJson)
                .requestedAt(requestedAt)
                .expiresAt(expiresAt)
                .build();
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public void markExecuted(Instant now) {
        this.status = ApprovalStatus.EXECUTED;
        this.executedAt = now;
    }

    public void markExpired() {
        this.status = ApprovalStatus.EXPIRED;
    }
}
