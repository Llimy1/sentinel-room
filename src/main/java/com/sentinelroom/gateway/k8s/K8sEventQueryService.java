package com.sentinelroom.gateway.k8s;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.CoreV1Event;
import io.kubernetes.client.openapi.models.CoreV1EventList;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class K8sEventQueryService {

    private final CoreV1Api coreV1Api;

    @Value("${sentinel.k8s.namespace}")
    private String defaultNamespace;

    public Map<String, Object> list(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);

        CoreV1EventList eventList;
        try {
            eventList = coreV1Api.listNamespacedEvent(namespace).execute();
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.events.list", exception);
        }

        List<Map<String, Object>> events = eventList.getItems().stream()
                .map(this::toSummary)
                .toList();

        return Map.of(
                "tool", "k8s.events.list",
                "mock", false,
                "namespace", namespace,
                "eventCount", events.size(),
                "events", events
        );
    }

    private Map<String, Object> toSummary(CoreV1Event event) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("type", event.getType());
        summary.put("reason", event.getReason());
        summary.put("message", event.getMessage());
        summary.put("count", event.getCount());
        summary.put("involvedObject", event.getInvolvedObject() != null
                ? event.getInvolvedObject().getKind() + "/" + event.getInvolvedObject().getName()
                : null);
        return summary;
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params == null ? null : params.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
