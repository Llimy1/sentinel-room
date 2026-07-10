package com.sentinelroom.incident.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Demo", description = "장애 대응 파이프라인 수동 검증용 데모 API")
public class DemoErrorController {

    @Operation(
            summary = "강제 오류 발생",
            description = "GlobalExceptionHandler → IncidentEvent 저장 흐름을 수동으로 검증하기 위해 항상 예외를 던진다."
    )
    @GetMapping("/demo/trigger-error")
    public void triggerError() {
        throw new IllegalStateException("데모 목적으로 강제 발생시킨 오류입니다.");
    }
}
