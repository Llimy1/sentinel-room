package com.sentinelroom.gateway.aws;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.rds.model.DBInstance;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesRequest;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesResponse;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RdsStatusQueryService {

    private final RdsClient rdsClient;

    public Map<String, Object> describeStatus(Map<String, Object> params) {
        String dbInstanceIdentifier = optionalString(params, "dbInstanceIdentifier");

        DescribeDbInstancesRequest.Builder requestBuilder = DescribeDbInstancesRequest.builder();
        if (dbInstanceIdentifier != null) {
            requestBuilder.dbInstanceIdentifier(dbInstanceIdentifier);
        }

        DescribeDbInstancesResponse response = rdsClient.describeDBInstances(requestBuilder.build());

        List<Map<String, Object>> instances = response.dbInstances().stream()
                .map(this::toSummary)
                .toList();

        return Map.of(
                "tool", "aws.rds.describe_status",
                "mock", false,
                "instanceCount", instances.size(),
                "instances", instances
        );
    }

    private Map<String, Object> toSummary(DBInstance instance) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("dbInstanceIdentifier", instance.dbInstanceIdentifier());
        summary.put("dbInstanceStatus", instance.dbInstanceStatus());
        summary.put("engine", instance.engine());
        summary.put("dbInstanceClass", instance.dbInstanceClass());
        summary.put("multiAZ", instance.multiAZ());
        summary.put("allocatedStorage", instance.allocatedStorage());
        if (instance.endpoint() != null) {
            summary.put("endpointAddress", instance.endpoint().address());
            summary.put("endpointPort", instance.endpoint().port());
        }
        return summary;
    }

    private String optionalString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        return value == null ? null : value.toString();
    }
}
