package com.sentinelroom.gateway.policy;

import java.util.Set;

public record AgentPolicy(
        String agentId,
        String role,
        Set<String> allowedTools,
        Set<String> deniedTools,
        Set<String> approvalRequiredTools,
        boolean readOnly,
        String environmentScope
) {
}
