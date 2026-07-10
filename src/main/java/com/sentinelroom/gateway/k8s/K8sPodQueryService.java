package com.sentinelroom.gateway.k8s;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1ContainerStatus;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodList;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class K8sPodQueryService {

    private final CoreV1Api coreV1Api;

    @Value("${sentinel.k8s.namespace}")
    private String defaultNamespace;

    public Map<String, Object> list(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);

        V1PodList podList;
        try {
            podList = coreV1Api.listNamespacedPod(namespace).execute();
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.pods.list", exception);
        }

        List<Map<String, Object>> pods = podList.getItems().stream()
                .map(this::toSummary)
                .toList();

        return Map.of(
                "tool", "k8s.pods.list",
                "mock", false,
                "namespace", namespace,
                "podCount", pods.size(),
                "pods", pods
        );
    }

    public Map<String, Object> describe(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);
        String podName = requireString(params, "podName");

        V1Pod pod;
        try {
            pod = coreV1Api.readNamespacedPod(podName, namespace).execute();
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.pods.describe", exception);
        }

        return Map.of(
                "tool", "k8s.pods.describe",
                "mock", false,
                "pod", toDetail(pod)
        );
    }

    private Map<String, Object> toSummary(V1Pod pod) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("name", pod.getMetadata() != null ? pod.getMetadata().getName() : null);
        summary.put("phase", pod.getStatus() != null ? pod.getStatus().getPhase() : null);
        summary.put("podIP", pod.getStatus() != null ? pod.getStatus().getPodIP() : null);
        summary.put("nodeName", pod.getSpec() != null ? pod.getSpec().getNodeName() : null);
        return summary;
    }

    private Map<String, Object> toDetail(V1Pod pod) {
        Map<String, Object> detail = new LinkedHashMap<>(toSummary(pod));
        List<Map<String, Object>> containerStatuses = pod.getStatus() != null
                && pod.getStatus().getContainerStatuses() != null
                ? pod.getStatus().getContainerStatuses().stream()
                        .map(this::toContainerStatusSummary)
                        .toList()
                : List.of();
        detail.put("containerStatuses", containerStatuses);
        return detail;
    }

    private Map<String, Object> toContainerStatusSummary(V1ContainerStatus status) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("name", status.getName());
        summary.put("ready", status.getReady());
        summary.put("restartCount", status.getRestartCount());
        summary.put("image", status.getImage());
        return summary;
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params == null ? null : params.get(key);
        return value == null ? defaultValue : value.toString();
    }

    private String requireString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("필수 파라미터 누락: " + key);
        }
        return value.toString();
    }
}
