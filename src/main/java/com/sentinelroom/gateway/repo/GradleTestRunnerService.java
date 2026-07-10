package com.sentinelroom.gateway.repo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * test.gradle.run 실구현. Gradle wrapper를 실제로 실행한다(다른 Gradle 데몬 빌드와 동시 실행되면
 * 느려질 수 있음 — Gradle 데몬이 알아서 직렬화하므로 실패는 아니고 지연만 발생).
 */
@Service
public class GradleTestRunnerService {

    private static final int TIMEOUT_SECONDS = 180;
    private static final int MAX_OUTPUT_CHARS = 20_000;

    private final Path repoRoot;

    public GradleTestRunnerService(@Value("${sentinel.repo.root}") String repoRoot) {
        this.repoRoot = Paths.get(repoRoot).toAbsolutePath().normalize();
    }

    public Map<String, Object> run(Map<String, Object> params) {
        String testClass = optionalString(params, "testClass");

        List<String> command = new ArrayList<>(List.of("./gradlew", "test", "--console=plain"));
        if (testClass != null) {
            command.add("--tests");
            command.add(testClass);
        }

        try {
            ProcessBuilder builder = new ProcessBuilder(command)
                    .directory(repoRoot.toFile())
                    .redirectErrorStream(true);
            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("test.gradle.run 타임아웃(" + TIMEOUT_SECONDS + "초 초과): " + testClass);
            }

            int exitCode = process.exitValue();
            boolean truncated = output.length() > MAX_OUTPUT_CHARS;
            String outputTail = truncated
                    ? output.substring(output.length() - MAX_OUTPUT_CHARS)
                    : output;

            return Map.of(
                    "tool", "test.gradle.run",
                    "mock", false,
                    "testClass", testClass == null ? "(전체)" : testClass,
                    "exitCode", exitCode,
                    "passed", exitCode == 0,
                    "outputTail", outputTail,
                    "outputTruncated", truncated
            );
        } catch (IOException exception) {
            throw new IllegalStateException("test.gradle.run 실행 실패: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("test.gradle.run 실행이 중단되었습니다", exception);
        }
    }

    private String optionalString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        return value == null || !StringUtils.hasText(value.toString()) ? null : value.toString();
    }
}
