package com.sentinelroom.gateway.k8s;

import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.AppsV1Api;
import io.kubernetes.client.openapi.models.V1Deployment;
import io.kubernetes.client.openapi.models.V1DeploymentList;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class K8sDeploymentQueryService {

    private final AppsV1Api appsV1Api;

    @Value("${sentinel.k8s.namespace}")
    private String defaultNamespace;

    public Map<String, Object> getStatus(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);
        String deploymentName = optionalString(params, "deploymentName", null);

        if (StringUtils.hasText(deploymentName)) {
            V1Deployment deployment;
            try {
                deployment = appsV1Api.readNamespacedDeployment(deploymentName, namespace).execute();
            } catch (ApiException exception) {
                throw new K8sApiCallException("k8s.deployments.get_status", exception);
            }
            return Map.of(
                    "tool", "k8s.deployments.get_status",
                    "mock", false,
                    "namespace", namespace,
                    "deployment", toSummary(deployment)
            );
        }

        V1DeploymentList deploymentList;
        try {
            deploymentList = appsV1Api.listNamespacedDeployment(namespace).execute();
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.deployments.get_status", exception);
        }
        List<Map<String, Object>> deployments = deploymentList.getItems().stream()
                .map(this::toSummary)
                .toList();

        return Map.of(
                "tool", "k8s.deployments.get_status",
                "mock", false,
                "namespace", namespace,
                "deploymentCount", deployments.size(),
                "deployments", deployments
        );
    }

    private Map<String, Object> toSummary(V1Deployment deployment) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("name", deployment.getMetadata() != null ? deployment.getMetadata().getName() : null);
        if (deployment.getStatus() != null) {
            summary.put("replicas", deployment.getStatus().getReplicas());
            summary.put("readyReplicas", deployment.getStatus().getReadyReplicas());
            summary.put("availableReplicas", deployment.getStatus().getAvailableReplicas());
            summary.put("updatedReplicas", deployment.getStatus().getUpdatedReplicas());
        }
        return summary;
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params == null ? null : params.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
