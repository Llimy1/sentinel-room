package com.sentinelroom.incident.api;

import com.sentinelroom.incident.api.dto.IncidentEventResponse;
import com.sentinelroom.incident.application.IncidentEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/v1/incidents", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Incidents", description = "Incident Event 조회 API")
public class IncidentController {

    private final IncidentEventService incidentEventService;

    @Operation(summary = "Incident 목록 조회", description = "발생 시각 역순으로 Incident Event 목록을 조회합니다.")
    @GetMapping
    public List<IncidentEventResponse> findIncidents() {
        return incidentEventService.findAll();
    }

    @Operation(summary = "Incident 단건 조회")
    @GetMapping("/{incidentId}")
    public IncidentEventResponse findIncident(@PathVariable UUID incidentId) {
        return incidentEventService.findById(incidentId);
    }
}
