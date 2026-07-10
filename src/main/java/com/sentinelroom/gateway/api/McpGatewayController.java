package com.sentinelroom.gateway.api;

import com.sentinelroom.gateway.api.dto.McpInvokeRequest;
import com.sentinelroom.gateway.api.dto.McpInvokeResponse;
import com.sentinelroom.gateway.application.McpGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "MCP Gateway", description = "agent별 MCP 권한 검사 + 감사 로그를 통제하는 Gateway API")
public class McpGatewayController {

    private final McpGatewayService mcpGatewayService;

    @Operation(
            summary = "MCP tool 호출",
            description = "agent policy(allowedTools/deniedTools/approvalRequiredTools/environmentScope)를 검사한 뒤 "
                    + "통과하면 mock MCP tool을 실행하고, 모든 시도를 audit log에 남긴다."
    )
    @PostMapping("/invoke")
    public McpInvokeResponse invoke(@Valid @RequestBody McpInvokeRequest request) {
        return mcpGatewayService.invoke(request);
    }
}
