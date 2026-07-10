package com.sentinelroom.gateway.k8s;

import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import io.kubernetes.client.custom.V1Patch;
import io.kubernetes.client.openapi.ApiClient;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.AppsV1Api;
import io.kubernetes.client.openapi.models.V1Deployment;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import io.kubernetes.client.openapi.models.V1ReplicaSet;
import io.kubernetes.client.openapi.models.V1ReplicaSetList;
import io.kubernetes.client.util.PatchUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * k8s.deployments.request_rollout_restart / request_rollback 실구현.
 * Remediation Agent 승인 이후에만 도달하는 경로(MVP4) — approvalRequiredTools라 Gateway가
 * 승인 전에는 이 서비스까지 절대 도달시키지 않는다.
 */
@Service
@RequiredArgsConstructor
public class K8sDeploymentActionService {

    private static final String RESTARTED_AT_ANNOTATION = "sentinelroom.io/restartedAt";
    private static final String REVISION_ANNOTATION = "deployment.kubernetes.io/revision";

    private final AppsV1Api appsV1Api;
    private final ApiClient apiClient;

    @Value("${sentinel.k8s.namespace}")
    private String defaultNamespace;

    public Map<String, Object> rolloutRestart(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);
        String deploymentName = requireString(params, "deploymentName");

        String patchJson = "{\"spec\":{\"template\":{\"metadata\":{\"annotations\":{\"%s\":\"%s\"}}}}}"
                .formatted(RESTARTED_AT_ANNOTATION, Instant.now());

        try {
            V1Deployment updated = PatchUtils.patch(
                    V1Deployment.class,
                    () -> appsV1Api.patchNamespacedDeployment(deploymentName, namespace, new V1Patch(patchJson)).buildCall(null),
                    V1Patch.PATCH_FORMAT_STRATEGIC_MERGE_PATCH,
                    apiClient
            );
            return Map.of(
                    "tool", "k8s.deployments.request_rollout_restart",
                    "mock", false,
                    "namespace", namespace,
                    "deploymentName", deploymentName,
                    "restartedAt", Instant.now().toString(),
                    "observedGeneration", updated.getStatus() != null ? String.valueOf(updated.getStatus().getObservedGeneration()) : "unknown"
            );
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.deployments.request_rollout_restart", exception);
        }
    }

    public Map<String, Object> rollback(Map<String, Object> params) {
        String namespace = optionalString(params, "namespace", defaultNamespace);
        String deploymentName = requireString(params, "deploymentName");

        try {
            V1Deployment deployment = appsV1Api.readNamespacedDeployment(deploymentName, namespace).execute();
            String currentRevisionStr = annotation(deployment.getMetadata(), REVISION_ANNOTATION);
            if (currentRevisionStr == null) {
                throw new IllegalStateException("현재 revision 정보를 찾을 수 없습니다: " + deploymentName);
            }
            long currentRevision = Long.parseLong(currentRevisionStr);

            Map<String, String> matchLabels = deployment.getSpec().getSelector().getMatchLabels();
            String labelSelector = matchLabels.entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .collect(Collectors.joining(","));

            V1ReplicaSetList replicaSetList = appsV1Api.listNamespacedReplicaSet(namespace)
                    .labelSelector(labelSelector)
                    .execute();

            V1ReplicaSet target = replicaSetList.getItems().stream()
                    .filter(rs -> revisionOf(rs) != null && revisionOf(rs) < currentRevision)
                    .max(Comparator.comparingLong(this::revisionOf))
                    .orElseThrow(() -> new IllegalStateException(
                            "롤백할 이전 revision을 찾을 수 없습니다 (revisionHistoryLimit로 이미 정리됐을 수 있음): " + deploymentName));

            // target(이전 revision)의 template을 그대로 직렬화만 하면 strategic merge patch의 plain map
            // 필드(annotations) 병합 규칙 때문에 원하는 대로 안 지워진다 — patch에 annotations가
            // 아예 없거나 빈 객체({})면 "머지할 게 없다"는 뜻이라 기존 키(예: 우리 rollout_restart가
            // 붙인 restartedAt)가 그대로 남는다(직접 겪은 버그 — 조용히 성공하는 것처럼 보이지만
            // 실제로는 무동작). 그래서 "현재 있지만 target엔 없는 키"만 골라 명시적으로 null을 채워
            // strategic merge patch의 "이 키를 지워라" 문법을 정확히 써야 한다.
            Gson gson = apiClient.getJSON().getGson();
            JsonObject templateJson = gson.toJsonTree(target.getSpec().getTemplate()).getAsJsonObject();
            JsonObject templateMetadata = templateJson.has("metadata") && !templateJson.get("metadata").isJsonNull()
                    ? templateJson.getAsJsonObject("metadata")
                    : new JsonObject();

            Map<String, String> targetAnnotations = annotationsOf(target.getSpec().getTemplate().getMetadata());
            Map<String, String> currentAnnotations = annotationsOf(deployment.getSpec().getTemplate().getMetadata());
            JsonObject annotationsPatch = new JsonObject();
            targetAnnotations.forEach(annotationsPatch::addProperty);
            currentAnnotations.keySet().stream()
                    .filter(key -> !targetAnnotations.containsKey(key))
                    .forEach(key -> annotationsPatch.add(key, JsonNull.INSTANCE));
            templateMetadata.add("annotations", annotationsPatch);
            templateJson.add("metadata", templateMetadata);
            String patchJson = "{\"spec\":{\"template\":" + templateJson + "}}";

            PatchUtils.patch(
                    V1Deployment.class,
                    () -> appsV1Api.patchNamespacedDeployment(deploymentName, namespace, new V1Patch(patchJson)).buildCall(null),
                    V1Patch.PATCH_FORMAT_STRATEGIC_MERGE_PATCH,
                    apiClient
            );

            return Map.of(
                    "tool", "k8s.deployments.request_rollback",
                    "mock", false,
                    "namespace", namespace,
                    "deploymentName", deploymentName,
                    "rolledBackFromRevision", currentRevision,
                    "rolledBackToRevision", revisionOf(target)
            );
        } catch (ApiException exception) {
            throw new K8sApiCallException("k8s.deployments.request_rollback", exception);
        }
    }

    private Long revisionOf(V1ReplicaSet replicaSet) {
        String value = annotation(replicaSet.getMetadata(), REVISION_ANNOTATION);
        return value == null ? null : Long.parseLong(value);
    }

    private String annotation(V1ObjectMeta metadata, String key) {
        if (metadata == null || metadata.getAnnotations() == null) {
            return null;
        }
        return metadata.getAnnotations().get(key);
    }

    private Map<String, String> annotationsOf(V1ObjectMeta metadata) {
        return metadata == null || metadata.getAnnotations() == null ? Map.of() : metadata.getAnnotations();
    }

    private String requireString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("필수 파라미터 누락: " + key);
        }
        return value.toString();
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params == null ? null : params.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
