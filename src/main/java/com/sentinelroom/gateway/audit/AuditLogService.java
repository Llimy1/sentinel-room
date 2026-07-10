package com.sentinelroom.gateway.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Transactional
    public void record(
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
        auditLogRepository.save(AuditLogEntity.record(
                incidentId, agentId, agentRole, toolName, requestTime,
                requestParamsSummary, resultStatus, errorMessage, approvalId, durationMs
        ));
    }
}
