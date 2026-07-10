package com.sentinelroom.gateway.policy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 10개 Codex subagent의 MCP 권한 정책 (Obsidian "MCP 에이전트 정책 프롬프트" 문서를 그대로 코드화).
 * 권한 경계는 보안 결정이라 런타임에 편집 가능한 설정 파일 대신 버전 관리되는 코드로 둔다.
 */
@Component
public class AgentPolicyRegistry {

    private final Map<String, AgentPolicy> policiesByAgentId;

    public AgentPolicyRegistry() {
        this.policiesByAgentId = Map.ofEntries(
                Map.entry("log-investigator", new AgentPolicy(
                        "log-investigator",
                        "Log Investigator",
                        Set.of("incident.read", "cloudwatch.logs.search", "cloudwatch.logs.get_trace"),
                        Set.of("repo.file.write", "db.query.write", "k8s.deployments.request_rollout_restart",
                                "k8s.deployments.request_rollback", "github.pr.merge", "slack.approval.request"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("infra-investigator", new AgentPolicy(
                        "infra-investigator",
                        "Infra Investigator",
                        Set.of("k8s.pods.list", "k8s.pods.describe", "k8s.deployments.get_status",
                                "k8s.services.describe", "k8s.events.list", "aws.rds.describe_status"),
                        Set.of("k8s.deployments.request_rollout_restart", "k8s.deployments.request_rollback",
                                "iam.modify", "security_group.modify", "db.query.write"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("deploy-diff-analyst", new AgentPolicy(
                        "deploy-diff-analyst",
                        "Deploy Diff Analyst",
                        Set.of("github.commit.list_recent", "github.diff.get", "github.pr.read", "github.pr.create_draft"),
                        Set.of("github.push", "github.pr.merge", "github.release.create", "deploy.production"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("db-impact-analyst", new AgentPolicy(
                        "db-impact-analyst",
                        "DB Impact Analyst",
                        Set.of("db.query.readonly"),
                        Set.of("db.query.write", "db.insert", "db.update", "db.delete", "db.ddl",
                                "db.transaction.write"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("code-path-analyst", new AgentPolicy(
                        "code-path-analyst",
                        "Code Path Analyst",
                        Set.of("repo.file.read", "repo.search"),
                        Set.of("repo.file.write", "test.gradle.run", "k8s.deployments.request_rollout_restart",
                                "db.query.write", "slack.thread.post"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("patch-writer", new AgentPolicy(
                        "patch-writer",
                        "Patch Writer",
                        Set.of("repo.file.read", "repo.file.write", "git.diff"),
                        Set.of("k8s.deployments.request_rollout_restart", "k8s.deployments.request_rollback",
                                "db.query.write", "slack.thread.post", "github.pr.merge", "deploy.production"),
                        Set.of(),
                        false,
                        "local"
                )),
                Map.entry("test-writer", new AgentPolicy(
                        "test-writer",
                        "Test Writer",
                        Set.of("repo.file.read", "repo.file.write", "test.gradle.run"),
                        Set.of("k8s.deployments.request_rollout_restart", "k8s.deployments.request_rollback",
                                "db.query.write", "deploy.production", "github.pr.merge"),
                        Set.of(),
                        false,
                        "local"
                )),
                Map.entry("risk-reviewer", new AgentPolicy(
                        "risk-reviewer",
                        "Risk Reviewer",
                        Set.of("repo.file.read", "github.diff.get", "git.diff"),
                        Set.of("repo.file.write", "db.query.write", "k8s.deployments.request_rollout_restart",
                                "github.pr.merge", "deploy.production"),
                        Set.of(),
                        true,
                        null
                )),
                Map.entry("incident-reporter", new AgentPolicy(
                        "incident-reporter",
                        "Incident Reporter",
                        Set.of("slack.thread.post", "slack.approval.request"),
                        Set.of("k8s.deployments.request_rollout_restart", "db.query.write", "repo.file.write",
                                "github.pr.merge", "deploy.production"),
                        Set.of(),
                        false,
                        null
                )),
                Map.entry("remediation-agent", new AgentPolicy(
                        "remediation-agent",
                        "Remediation Agent",
                        Set.of("k8s.deployments.get_status"),
                        Set.of("db.query.write", "iam.modify", "security_group.modify", "github.pr.merge",
                                "deploy.production_without_approval"),
                        Set.of("k8s.deployments.request_rollout_restart", "k8s.deployments.request_rollback"),
                        false,
                        null
                ))
        );
    }

    public AgentPolicy findByAgentId(String agentId) {
        return policiesByAgentId.get(agentId);
    }
}
