package com.sentinelroom;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
class SentinelRoomApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.4-alpine");

    @Test
    void contextLoads() {
        // Flyway 마이그레이션(V1, V2)이 실제 Postgres에 적용되고, JPA 엔티티 매핑이
        // 스키마와 일치해야(hibernate.ddl-auto=validate) 컨텍스트가 뜬다.
    }
}
