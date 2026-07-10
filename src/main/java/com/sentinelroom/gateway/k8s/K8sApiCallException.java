package com.sentinelroom.gateway.k8s;

import io.kubernetes.client.openapi.ApiException;

/**
 * K8s Java client의 checked {@link ApiException}을 Gateway 전체가 쓰는
 * unchecked 예외 흐름(McpGatewayService의 audit ERROR 기록 → GlobalExceptionHandler)에 맞춘다.
 */
public class K8sApiCallException extends RuntimeException {

    public K8sApiCallException(String toolName, ApiException cause) {
        super(toolName + " 호출 실패 (HTTP " + cause.getCode() + "): " + cause.getResponseBody(), cause);
    }
}
