package com.sentinelroom.gateway.k8s;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Service;
import io.kubernetes.client.openapi.models.V1ServiceList;
import io.kubernetes.client.openapi.models.V1ServicePort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class K8sServiceQueryService {

    private final CoreV1Api coreV1Api;

    @Value("${sentinel.k8s.namespace}")
    private String defaultNamespace;

    public Map<String, Object> describe(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);
        String serviceName = optionalString(params, "serviceName", null);

        if (StringUtils.hasText(serviceName)) {
            V1Service service;
            try {
                service = coreV1Api.readNamespacedService(serviceName, namespace).execute();
            } catch (ApiException exception) {
                throw new K8sApiCallException("k8s.services.describe", exception);
            }
            return Map.of(
                    "tool", "k8s.services.describe",
                    "mock", false,
                    "namespace", namespace,
                    "service", toSummary(service)
            );
        }

        V1ServiceList serviceList;
        try {
            serviceList = coreV1Api.listNamespacedService(namespace).execute();
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.services.describe", exception);
        }
        List<Map<String, Object>> services = serviceList.getItems().stream()
                .map(this::toSummary)
                .toList();

        return Map.of(
                "tool", "k8s.services.describe",
                "mock", false,
                "namespace", namespace,
                "serviceCount", services.size(),
                "services", services
        );
    }

    private Map<String, Object> toSummary(V1Service service) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("name", service.getMetadata() != null ? service.getMetadata().getName() : null);
        if (service.getSpec() != null) {
            summary.put("type", service.getSpec().getType());
            summary.put("clusterIP", service.getSpec().getClusterIP());
            List<Integer> ports = service.getSpec().getPorts() == null
                    ? List.of()
                    : service.getSpec().getPorts().stream().map(V1ServicePort::getPort).toList();
            summary.put("ports", ports);
        }
        return summary;
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params == null ? null : params.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
