package com.sentinelroom.incident.api;

import com.sentinelroom.incident.application.GreetingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * MVP3(코드 수정/테스트/PR 초안 자동화) subagent 체인을 실제 데이터로 검증하기 위해
 * 의도적으로 심어둔 버그. {@code userName} 없이 호출하면 {@link GreetingService}에서
 * NullPointerException이 발생한다 — Patch Writer가 null guard로 고쳐야 하는 시나리오.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Demo", description = "장애 대응 파이프라인 수동 검증용 데모 API")
public class DemoNpeController {

    private final GreetingService greetingService;

    @Operation(
            summary = "의도적 NPE 버그",
            description = "userName 파라미터 없이 호출하면 GreetingService에서 NullPointerException이 발생한다 (MVP3 subagent 체인 검증용)."
    )
    @GetMapping("/demo/trigger-npe")
    public String triggerNpe(@RequestParam(required = false) String userName) {
        return greetingService.buildGreeting(userName);
    }
}
