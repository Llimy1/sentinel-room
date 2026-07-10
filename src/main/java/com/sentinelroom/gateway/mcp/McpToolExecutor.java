package com.sentinelroom.gateway.mcp;

import com.sentinelroom.gateway.aws.CloudWatchLogsQueryService;
import com.sentinelroom.gateway.aws.RdsStatusQueryService;
import com.sentinelroom.gateway.db.DbReadonlyQueryService;
import com.sentinelroom.gateway.github.GitHubQueryService;
import com.sentinelroom.gateway.k8s.K8sDeploymentActionService;
import com.sentinelroom.gateway.k8s.K8sDeploymentQueryService;
import com.sentinelroom.gateway.k8s.K8sEventQueryService;
import com.sentinelroom.gateway.k8s.K8sPodQueryService;
import com.sentinelroom.gateway.k8s.K8sServiceQueryService;
import com.sentinelroom.gateway.repo.GradleTestRunnerService;
import com.sentinelroom.gateway.repo.RepoFileService;
import com.sentinelroom.gateway.slack.SlackToolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * MCP tool 실행기. 여기 등록된 tool은 전부 실구현(mock 없음): cloudwatch.logs.search,
 * aws.rds.describe_status(AWS SDK), k8s.pods.list/describe, k8s.deployments.get_status,
 * k8s.services.describe, k8s.events.list(K8s Java client), github.commit.list_recent,
 * github.diff.get, github.pr.read/create_draft(RestClient), db.query.readonly(JDBC, read-only
 * connection), repo.file.read/write, repo.search, git.diff(파일시스템/git 프로세스),
 * test.gradle.run(Gradle 프로세스), slack.thread.post/slack.approval.request(Incoming Webhook,
 * 텍스트만 지원), k8s.deployments.request_rollout_restart/rollback(K8s Java client, 실제 쓰기).
 * 마지막 2개는 approvalRequiredTools라 {@code gateway.approval.ApprovalService.approve(token)}를
 * 거쳐야만 이 executor까지 도달한다 — Gateway가 승인 전에는 절대 직접 호출하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class McpToolExecutor {

    private final CloudWatchLogsQueryService cloudWatchLogsQueryService;
    private final RdsStatusQueryService rdsStatusQueryService;
    private final K8sPodQueryService k8sPodQueryService;
    private final K8sDeploymentQueryService k8sDeploymentQueryService;
    private final K8sServiceQueryService k8sServiceQueryService;
    private final K8sEventQueryService k8sEventQueryService;
    private final GitHubQueryService gitHubQueryService;
    private final DbReadonlyQueryService dbReadonlyQueryService;
    private final RepoFileService repoFileService;
    private final GradleTestRunnerService gradleTestRunnerService;
    private final SlackToolService slackToolService;
    private final K8sDeploymentActionService k8sDeploymentActionService;

    public Map<String, Object> execute(String toolName, Map<String, Object> params) {
        return switch (toolName) {
            case "cloudwatch.logs.search" -> cloudWatchLogsQueryService.search(params);
            case "aws.rds.describe_status" -> rdsStatusQueryService.describeStatus(params);
            case "k8s.pods.list" -> k8sPodQueryService.list(params);
            case "k8s.pods.describe" -> k8sPodQueryService.describe(params);
            case "k8s.deployments.get_status" -> k8sDeploymentQueryService.getStatus(params);
            case "k8s.services.describe" -> k8sServiceQueryService.describe(params);
            case "k8s.events.list" -> k8sEventQueryService.list(params);
            case "github.commit.list_recent" -> gitHubQueryService.listRecentCommits(params);
            case "github.diff.get" -> gitHubQueryService.getDiff(params);
            case "github.pr.read" -> gitHubQueryService.getPullRequest(params);
            case "github.pr.create_draft" -> gitHubQueryService.createDraftPullRequest(params);
            case "db.query.readonly" -> dbReadonlyQueryService.query(params);
            case "repo.file.read" -> repoFileService.read(params);
            case "repo.file.write" -> repoFileService.write(params);
            case "repo.search" -> repoFileService.search(params);
            case "git.diff" -> repoFileService.diff(params);
            case "test.gradle.run" -> gradleTestRunnerService.run(params);
            case "slack.thread.post" -> slackToolService.postThread(params);
            case "slack.approval.request" -> slackToolService.approvalRequest(params);
            case "k8s.deployments.request_rollout_restart" -> k8sDeploymentActionService.rolloutRestart(params);
            case "k8s.deployments.request_rollback" -> k8sDeploymentActionService.rollback(params);
            default -> notYetImplemented(toolName);
        };
    }

    private Map<String, Object> notYetImplemented(String toolName) {
        return Map.of(
                "tool", toolName,
                "mock", true,
                "note", "이 MCP tool의 실구현은 아직 없습니다"
        );
    }
}
