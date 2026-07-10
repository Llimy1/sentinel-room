package com.sentinelroom.gateway.github;

import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GitHubQueryService {

    private final RestClient gitHubRestClient;

    public Map<String, Object> listRecentCommits(Map<String, Object> params) {
        String owner = requireString(params, "owner");
        String repo = requireString(params, "repo");
        int limit = optionalInt(params, "limit", 10);

        List<Map<String, Object>> commits = gitHubRestClient.get()
                .uri("/repos/{owner}/{repo}/commits?per_page={limit}", owner, repo, limit)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });

        List<Map<String, Object>> summarized = (commits == null ? List.<Map<String, Object>>of() : commits).stream()
                .map(this::toCommitSummary)
                .toList();

        return Map.of(
                "tool", "github.commit.list_recent",
                "mock", false,
                "owner", owner,
                "repo", repo,
                "commitCount", summarized.size(),
                "commits", summarized
        );
    }

    public Map<String, Object> getDiff(Map<String, Object> params) {
        String owner = requireString(params, "owner");
        String repo = requireString(params, "repo");
        String sha = requireString(params, "sha");

        Map<String, Object> commit = gitHubRestClient.get()
                .uri("/repos/{owner}/{repo}/commits/{sha}", owner, repo, sha)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = commit == null
                ? List.<Map<String, Object>>of()
                : (List<Map<String, Object>>) commit.getOrDefault("files", List.of());

        List<Map<String, Object>> fileSummaries = files.stream()
                .map(this::toFileSummary)
                .toList();

        return Map.of(
                "tool", "github.diff.get",
                "mock", false,
                "owner", owner,
                "repo", repo,
                "sha", sha,
                "fileCount", fileSummaries.size(),
                "files", fileSummaries
        );
    }

    public Map<String, Object> createDraftPullRequest(Map<String, Object> params) {
        String owner = requireString(params, "owner");
        String repo = requireString(params, "repo");
        String title = requireString(params, "title");
        String head = requireString(params, "head");
        String base = optionalString(params, "base", "main");
        String body = optionalString(params, "body", "");

        Map<String, Object> requestBody = Map.of(
                "title", title,
                "head", head,
                "base", base,
                "body", body,
                "draft", true
        );

        Map<String, Object> pr = gitHubRestClient.post()
                .uri("/repos/{owner}/{repo}/pulls", owner, repo)
                .body(requestBody)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });

        Map<String, Object> summary = new LinkedHashMap<>();
        if (pr != null) {
            summary.put("number", pr.get("number"));
            summary.put("title", pr.get("title"));
            summary.put("state", pr.get("state"));
            summary.put("draft", pr.get("draft"));
            summary.put("htmlUrl", pr.get("html_url"));
        }

        return Map.of(
                "tool", "github.pr.create_draft",
                "mock", false,
                "owner", owner,
                "repo", repo,
                "pullRequest", summary
        );
    }

    public Map<String, Object> getPullRequest(Map<String, Object> params) {
        String owner = requireString(params, "owner");
        String repo = requireString(params, "repo");
        String pullNumber = requireString(params, "pullNumber");

        Map<String, Object> pr = gitHubRestClient.get()
                .uri("/repos/{owner}/{repo}/pulls/{pullNumber}", owner, repo, pullNumber)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });

        Map<String, Object> summary = new LinkedHashMap<>();
        if (pr != null) {
            summary.put("number", pr.get("number"));
            summary.put("title", pr.get("title"));
            summary.put("state", pr.get("state"));
            summary.put("mergedAt", pr.get("merged_at"));
            summary.put("htmlUrl", pr.get("html_url"));
        }

        return Map.of(
                "tool", "github.pr.read",
                "mock", false,
                "pullRequest", summary
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toCommitSummary(Map<String, Object> commit) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("sha", commit.get("sha"));
        Object commitDetail = commit.get("commit");
        if (commitDetail instanceof Map<?, ?> detailMap) {
            Map<String, Object> detail = (Map<String, Object>) detailMap;
            summary.put("message", detail.get("message"));
            Object author = detail.get("author");
            if (author instanceof Map<?, ?> authorMap) {
                summary.put("authorName", ((Map<String, Object>) authorMap).get("name"));
                summary.put("date", ((Map<String, Object>) authorMap).get("date"));
            }
        }
        return summary;
    }

    private Map<String, Object> toFileSummary(Map<String, Object> file) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("filename", file.get("filename"));
        summary.put("status", file.get("status"));
        summary.put("additions", file.get("additions"));
        summary.put("deletions", file.get("deletions"));
        summary.put("changes", file.get("changes"));
        return summary;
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
        return value == null || value.toString().isBlank() ? defaultValue : value.toString();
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
