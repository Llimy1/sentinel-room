package com.sentinelroom.incident.api.dto;

import com.sentinelroom.incident.persistence.entity.IncidentEventEntity;
import com.sentinelroom.incident.persistence.entity.IncidentSeverity;
import com.sentinelroom.incident.persistence.entity.IncidentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Incident Event 응답")
public record IncidentEventResponse(
        @Schema(description = "Incident ID") UUID incidentId,
        @Schema(description = "서비스명", example = "sentinel-room") String serviceName,
        @Schema(description = "환경", example = "local") String environment,
        @Schema(description = "요청 경로", example = "/demo/trigger-error") String endpoint,
        @Schema(description = "HTTP 메서드", example = "GET") String httpMethod,
        @Schema(description = "HTTP 상태 코드", example = "500") int statusCode,
        @Schema(description = "Trace ID") String traceId,
        @Schema(description = "Request ID") String requestId,
        @Schema(description = "에러 메시지") String errorMessage,
        @Schema(description = "스택 트레이스") String stackTrace,
        @Schema(description = "발생 시각") Instant occurredAt,
        @Schema(description = "커밋 해시 (알 수 없으면 null)") String commitHash,
        @Schema(description = "배포 버전 (알 수 없으면 null)") String deploymentVersion,
        @Schema(description = "심각도") IncidentSeverity severity,
        @Schema(description = "처리 상태") IncidentStatus status
) {

    public static IncidentEventResponse from(IncidentEventEntity entity) {
        return new IncidentEventResponse(
                entity.getId(),
                entity.getServiceName(),
                entity.getEnvironment(),
                entity.getEndpoint(),
                entity.getHttpMethod(),
                entity.getStatusCode(),
                entity.getTraceId(),
                entity.getRequestId(),
                entity.getErrorMessage(),
                entity.getStackTrace(),
                entity.getOccurredAt(),
                entity.getCommitHash(),
                entity.getDeploymentVersion(),
                entity.getSeverity(),
                entity.getStatus()
        );
    }
}
