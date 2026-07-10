package com.sentinelroom.incident.persistence.entity;

import com.sentinelroom.common.persistence.entity.BaseTimeEntity;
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
@Table(name = "incident_event")
public class IncidentEventEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @UuidGenerator
    private UUID id;

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Column(nullable = false, length = 50)
    private String environment;

    @Column(nullable = false, length = 500)
    private String endpoint;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Column(name = "status_code", nullable = false)
    private int statusCode;

    @Column(name = "trace_id", nullable = false, length = 100)
    private String traceId;

    @Column(name = "request_id", nullable = false, length = 100)
    private String requestId;

    @Column(name = "error_message", nullable = false, columnDefinition = "text")
    private String errorMessage;

    @Column(name = "stack_trace", nullable = false, columnDefinition = "text")
    private String stackTrace;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "commit_hash", length = 100)
    private String commitHash;

    @Column(name = "deployment_version", length = 100)
    private String deploymentVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentStatus status;

    @Builder(access = AccessLevel.PRIVATE)
    private IncidentEventEntity(
            String serviceName,
            String environment,
            String endpoint,
            String httpMethod,
            int statusCode,
            String traceId,
            String requestId,
            String errorMessage,
            String stackTrace,
            Instant occurredAt,
            String commitHash,
            String deploymentVersion,
            IncidentSeverity severity
    ) {
        this.serviceName = serviceName;
        this.environment = environment;
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
        this.statusCode = statusCode;
        this.traceId = traceId;
        this.requestId = requestId;
        this.errorMessage = errorMessage;
        this.stackTrace = stackTrace;
        this.occurredAt = occurredAt;
        this.commitHash = commitHash;
        this.deploymentVersion = deploymentVersion;
        this.severity = severity;
        this.status = IncidentStatus.OPEN;
    }

    public static IncidentEventEntity capture(
            String serviceName,
            String environment,
            String endpoint,
            String httpMethod,
            int statusCode,
            String traceId,
            String requestId,
            String errorMessage,
            String stackTrace,
            Instant occurredAt,
            String commitHash,
            String deploymentVersion,
            IncidentSeverity severity
    ) {
        return IncidentEventEntity.builder()
                .serviceName(serviceName)
                .environment(environment)
                .endpoint(endpoint)
                .httpMethod(httpMethod)
                .statusCode(statusCode)
                .traceId(traceId)
                .requestId(requestId)
                .errorMessage(errorMessage)
                .stackTrace(stackTrace)
                .occurredAt(occurredAt)
                .commitHash(commitHash)
                .deploymentVersion(deploymentVersion)
                .severity(severity)
                .build();
    }
}
