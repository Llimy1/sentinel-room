package com.sentinelroom.gateway.api;

import com.sentinelroom.gateway.api.dto.ApprovalDecisionRequest;
import com.sentinelroom.gateway.approval.ApprovalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * MVP4 승인 제출 API. Slack Interactive 버튼(ngrok 등 외부 콜백 인프라 필요, 스코프 밖) 대신
 * Slack에 게시된 토큰을 사람이 직접 이 API로 제출하는 방식으로 승인한다.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "MCP Approval", description = "approvalRequiredTools 승인 토큰 제출 API")
public class ApprovalController {

    private final ApprovalService approvalService;

    @Operation(
            summary = "승인 토큰 제출",
            description = "PENDING 상태의 유효한 토큰이면 원래 요청된 tool을 실제로 실행하고 audit log에 approvalId를 남긴다."
    )
    @PostMapping("/approve")
    public Map<String, Object> approve(@Valid @RequestBody ApprovalDecisionRequest request) {
        return approvalService.approve(request.token());
    }
}
