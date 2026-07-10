package com.sentinelroom.gateway.aws;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.rds.RdsClient;

/**
 * AWS SDK 클라이언트 빈 설정. 자격증명은 코드에 두지 않고 기본 자격증명 체인
 * (환경변수 → ~/.aws/credentials → 인스턴스 프로파일 순)을 그대로 쓴다.
 */
@Configuration
public class AwsClientConfig {

    @Bean
    public CloudWatchLogsClient cloudWatchLogsClient(@Value("${sentinel.aws.region}") String region) {
        return CloudWatchLogsClient.builder()
                .region(Region.of(region))
                .build();
    }

    @Bean
    public RdsClient rdsClient(@Value("${sentinel.aws.region}") String region) {
        return RdsClient.builder()
                .region(Region.of(region))
                .build();
    }
}
