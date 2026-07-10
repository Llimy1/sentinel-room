package com.sentinelroom.gateway.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.UUID;

@Schema(description = "MCP Gateway 호출 요청")
public record McpInvokeRequest(
        @Schema(description = "호출하는 agent ID", example = "log-investigator")
        @NotBlank String agentId,

        @Schema(description = "이 호출이 속한 Incident ID")
        @NotNull UUID incidentId,

        @Schema(description = "호출할 MCP tool 이름", example = "cloudwatch.logs.search")
        @NotBlank String toolName,

        @Schema(description = "tool 파라미터")
        Map<String, Object> params
) {
}
