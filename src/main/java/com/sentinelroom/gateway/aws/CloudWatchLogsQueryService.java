package com.sentinelroom.gateway.aws;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.cloudwatchlogs.model.FilterLogEventsRequest;
import software.amazon.awssdk.services.cloudwatchlogs.model.FilterLogEventsResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CloudWatchLogsQueryService {

    private final CloudWatchLogsClient cloudWatchLogsClient;

    public Map<String, Object> search(Map<String, Object> params) {
        String logGroupName = requireString(params, "logGroupName");
        String filterPattern = optionalString(params, "filterPattern");
        int limit = optionalInt(params, "limit", 20);

        FilterLogEventsRequest.Builder requestBuilder = FilterLogEventsRequest.builder()
                .logGroupName(logGroupName)
                .limit(limit);
        if (filterPattern != null) {
            requestBuilder.filterPattern(filterPattern);
        }

        FilterLogEventsResponse response = cloudWatchLogsClient.filterLogEvents(requestBuilder.build());

        List<Map<String, Object>> events = response.events().stream()
                .map(event -> Map.<String, Object>of(
                        "timestamp", Instant.ofEpochMilli(event.timestamp()).toString(),
                        "message", event.message(),
                        "logStreamName", event.logStreamName()
                ))
                .toList();

        return Map.of(
                "tool", "cloudwatch.logs.search",
                "mock", false,
                "logGroupName", logGroupName,
                "eventCount", events.size(),
                "events", events
        );
    }

    private String requireString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("필수 파라미터 누락: " + key);
        }
        return value.toString();
    }

    private String optionalString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        return value == null ? null : value.toString();
    }

    private int optionalInt(Map<String, Object> params, String key, int defaultValue) {
        Object value = params == null ? null : params.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
    }
}
