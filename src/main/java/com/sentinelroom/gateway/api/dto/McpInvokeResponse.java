package com.sentinelroom.gateway.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(description = "MCP Gateway 호출 응답")
public record McpInvokeResponse(
        @Schema(description = "판정 결과", example = "ALLOWED") String status,
        @Schema(description = "판정 사유 (거부/승인필요 시)") String message,
        @Schema(description = "tool 실행 결과 (허용된 경우만)") Map<String, Object> result
) {
}
