package com.sentinelroom.gateway.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "승인 토큰 제출 요청")
public record ApprovalDecisionRequest(
        @Schema(description = "요청 시 발급된 승인 토큰", example = "b1f2c3d4-...") @NotBlank String token
) {
}
