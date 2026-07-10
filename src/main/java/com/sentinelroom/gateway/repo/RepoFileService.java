package com.sentinelroom.gateway.repo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * repo.file.read / repo.file.write / repo.search / git.diff 실구현.
 * 모든 경로 파라미터는 레포 루트({@code sentinel.repo.root}) 기준 상대 경로로만 받고,
 * 정규화 후 루트를 벗어나면 거부한다(path traversal 방지).
 */
@Service
public class RepoFileService {

    private static final int MAX_READ_CHARS = 100_000;
    private static final int DEFAULT_MAX_SEARCH_RESULTS = 20;
    private static final int MAX_SEARCH_RESULTS = 100;
    private static final Set<String> SEARCHABLE_EXTENSIONS = Set.of(
            ".java", ".js", ".ts", ".md", ".yml", ".yaml", ".sql", ".gradle", ".toml", ".json", ".properties");
    private static final Set<String> SKIP_DIR_NAMES = Set.of(
            ".git", ".gradle", "build", "node_modules", ".codex-home", ".idea");
    private static final Set<String> BLOCKED_RELATIVE_PREFIXES = Set.of(".git", ".env", ".codex-home");

    private final Path repoRoot;

    public RepoFileService(@Value("${sentinel.repo.root}") String repoRoot) {
        this.repoRoot = Paths.get(repoRoot).toAbsolutePath().normalize();
    }

    public Map<String, Object> read(Map<String, Object> params) {
        String filePath = requireString(params, "filePath");
        Path resolved = resolveSafePath(filePath);

        if (!Files.exists(resolved) || !Files.isRegularFile(resolved)) {
            throw new IllegalArgumentException("파일이 존재하지 않습니다: " + filePath);
        }

        try {
            String content = Files.readString(resolved, StandardCharsets.UTF_8);
            boolean truncated = content.length() > MAX_READ_CHARS;
            String returned = truncated ? content.substring(0, MAX_READ_CHARS) : content;
            return Map.of(
                    "tool", "repo.file.read",
                    "mock", false,
                    "filePath", filePath,
                    "content", returned,
                    "truncated", truncated
            );
        } catch (IOException exception) {
            throw new IllegalStateException("파일 읽기 실패: " + filePath + " (" + exception.getMessage() + ")", exception);
        }
    }

    public Map<String, Object> write(Map<String, Object> params) {
        String filePath = requireString(params, "filePath");
        String content = requireString(params, "content");
        Path resolved = resolveSafePath(filePath);
        rejectBlockedPath(filePath);

        try {
            if (resolved.getParent() != null) {
                Files.createDirectories(resolved.getParent());
            }
            Files.writeString(resolved, content, StandardCharsets.UTF_8);
            return Map.of(
                    "tool", "repo.file.write",
                    "mock", false,
                    "filePath", filePath,
                    "bytesWritten", content.getBytes(StandardCharsets.UTF_8).length
            );
        } catch (IOException exception) {
            throw new IllegalStateException("파일 쓰기 실패: " + filePath + " (" + exception.getMessage() + ")", exception);
        }
    }

    public Map<String, Object> search(Map<String, Object> params) {
        String query = requireString(params, "query");
        int maxResults = optionalMaxResults(params);
        String needle = query.toLowerCase();

        List<Map<String, Object>> matches = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(repoRoot)) {
            paths.filter(Files::isRegularFile)
                    .filter(this::isSearchable)
                    .filter(path -> !isUnderSkippedDir(path))
                    .forEach(path -> {
                        if (matches.size() >= maxResults) {
                            return;
                        }
                        matches.addAll(searchInFile(path, needle, maxResults - matches.size()));
                    });
        } catch (IOException exception) {
            throw new IllegalStateException("레포 검색 실패: " + exception.getMessage(), exception);
        }

        return Map.of(
                "tool", "repo.search",
                "mock", false,
                "query", query,
                "matchCount", matches.size(),
                "matches", matches
        );
    }

    public Map<String, Object> diff(Map<String, Object> params) {
        String filePath = optionalString(params, "filePath");
        List<String> command = new ArrayList<>(List.of("git", "diff"));
        if (filePath != null) {
            resolveSafePath(filePath);
            command.add("--");
            command.add(filePath);
        }

        String output = runProcess(command, 10);
        return Map.of(
                "tool", "git.diff",
                "mock", false,
                "filePath", filePath == null ? "(전체)" : filePath,
                "diff", output,
                "hasChanges", !output.isBlank()
        );
    }

    private List<Map<String, Object>> searchInFile(Path path, String needleLower, int remaining) {
        List<Map<String, Object>> results = new ArrayList<>();
        try {
            if (Files.size(path) > 1_000_000) {
                return results;
            }
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size() && results.size() < remaining; i++) {
                if (lines.get(i).toLowerCase().contains(needleLower)) {
                    results.add(Map.of(
                            "filePath", repoRoot.relativize(path).toString(),
                            "lineNumber", i + 1,
                            "line", lines.get(i).strip()
                    ));
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // 바이너리/인코딩 문제 파일은 건너뛴다
        }
        return results;
    }

    private boolean isSearchable(Path path) {
        String name = path.getFileName().toString();
        return SEARCHABLE_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private boolean isUnderSkippedDir(Path path) {
        Path relative = repoRoot.relativize(path);
        for (Path segment : relative) {
            if (SKIP_DIR_NAMES.contains(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    private String runProcess(List<String> command, int timeoutSeconds) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command)
                    .directory(repoRoot.toFile())
                    .redirectErrorStream(true);
            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("명령 실행 타임아웃: " + String.join(" ", command));
            }
            return output;
        } catch (IOException exception) {
            throw new IllegalStateException("명령 실행 실패: " + String.join(" ", command) + " (" + exception.getMessage() + ")", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("명령 실행이 중단되었습니다: " + String.join(" ", command), exception);
        }
    }

    private Path resolveSafePath(String filePath) {
        Path resolved = repoRoot.resolve(filePath).normalize();
        if (!resolved.startsWith(repoRoot)) {
            throw new IllegalArgumentException("경로가 레포 루트를 벗어납니다: " + filePath);
        }
        return resolved;
    }

    private void rejectBlockedPath(String filePath) {
        String normalized = filePath.replace('\\', '/');
        for (String blocked : BLOCKED_RELATIVE_PREFIXES) {
            if (normalized.equals(blocked) || normalized.startsWith(blocked + "/")) {
                throw new IllegalArgumentException("이 경로는 쓰기가 금지되어 있습니다: " + filePath);
            }
        }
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
        return value == null || !StringUtils.hasText(value.toString()) ? null : value.toString();
    }

    private int optionalMaxResults(Map<String, Object> params) {
        Object value = params == null ? null : params.get("maxResults");
        if (value == null) {
            return DEFAULT_MAX_SEARCH_RESULTS;
        }
        int requested = Integer.parseInt(value.toString());
        return Math.min(Math.max(requested, 1), MAX_SEARCH_RESULTS);
    }
}
