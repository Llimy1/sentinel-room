import { z } from "zod";

// 각 subagent 역할(agentId)이 호출할 수 있는 MCP tool 정의.
// [[MCP 에이전트 정책 프롬프트]]의 allowedTools를 그대로 노출 스펙으로 옮긴 것 —
// 실제 허용/차단 판정은 어차피 Sentinel Room Gateway가 다시 하므로, 여기서는 "이 역할이 볼 수 있는 tool 목록"만 결정한다.
// 10개 역할 전부 등록됨(2026-07-10). repo.*/git.diff/test.gradle.run/slack.*/k8s.deployments.request_*는
// Gateway McpToolExecutor에 아직 실구현이 없어 mock 응답("이 MCP tool의 실구현은 아직 없습니다")을 그대로 반환한다.

const commonIncidentId = { incidentId: z.string().uuid().describe("분석 대상 Incident ID") };

export const TOOLS_BY_AGENT = {
  "log-investigator": [
    {
      name: "cloudwatch.logs.search",
      description: "CloudWatch Logs에서 로그 그룹을 검색한다.",
      shape: {
        ...commonIncidentId,
        logGroupName: z.string().describe("CloudWatch 로그 그룹 이름"),
        filterPattern: z.string().optional().describe("필터 패턴 (선택)"),
        limit: z.number().int().optional().describe("최대 조회 개수 (기본 20)"),
      },
    },
    {
      name: "cloudwatch.logs.get_trace",
      description: "특정 traceId로 관련 로그를 조회한다.",
      shape: {
        ...commonIncidentId,
        traceId: z.string().describe("조회할 traceId"),
      },
    },
  ],
  "infra-investigator": [
    {
      name: "k8s.pods.list",
      description: "K8s namespace의 Pod 목록을 조회한다.",
      shape: { ...commonIncidentId, namespace: z.string().optional() },
    },
    {
      name: "k8s.pods.describe",
      description: "특정 Pod의 상세 상태를 조회한다.",
      shape: { ...commonIncidentId, namespace: z.string().optional(), podName: z.string() },
    },
    {
      name: "k8s.deployments.get_status",
      description: "K8s Deployment 상태를 조회한다 (deploymentName 생략 시 전체 목록).",
      shape: { ...commonIncidentId, namespace: z.string().optional(), deploymentName: z.string().optional() },
    },
    {
      name: "k8s.services.describe",
      description: "K8s Service 상태를 조회한다 (serviceName 생략 시 전체 목록).",
      shape: { ...commonIncidentId, namespace: z.string().optional(), serviceName: z.string().optional() },
    },
    {
      name: "k8s.events.list",
      description: "K8s namespace의 최근 이벤트 목록을 조회한다.",
      shape: { ...commonIncidentId, namespace: z.string().optional() },
    },
    {
      name: "aws.rds.describe_status",
      description: "RDS 인스턴스 상태를 조회한다 (dbInstanceIdentifier 생략 시 전체 목록).",
      shape: { ...commonIncidentId, dbInstanceIdentifier: z.string().optional() },
    },
  ],
  "deploy-diff-analyst": [
    {
      name: "github.commit.list_recent",
      description: "저장소의 최근 commit 목록을 조회한다.",
      shape: {
        ...commonIncidentId,
        owner: z.string(),
        repo: z.string(),
        limit: z.number().int().optional(),
      },
    },
    {
      name: "github.diff.get",
      description: "특정 commit의 변경 파일/diff를 조회한다.",
      shape: { ...commonIncidentId, owner: z.string(), repo: z.string(), sha: z.string() },
    },
    {
      name: "github.pr.read",
      description: "특정 PR의 상태/제목/머지 시각을 조회한다.",
      shape: { ...commonIncidentId, owner: z.string(), repo: z.string(), pullNumber: z.string() },
    },
    {
      name: "github.pr.create_draft",
      description: "draft pull request를 생성한다 (merge는 별도 승인 없이는 불가, 이 tool로도 불가).",
      shape: {
        ...commonIncidentId,
        owner: z.string(),
        repo: z.string(),
        title: z.string(),
        head: z.string().describe("PR을 만들 소스 브랜치명"),
        base: z.string().optional().describe("대상 브랜치 (기본 main)"),
        body: z.string().optional().describe("PR 본문"),
      },
    },
  ],
  "db-impact-analyst": [
    {
      name: "db.query.readonly",
      description: "read-only SQL(select/explain)만 실행한다. write/DDL/transaction 제어 statement는 Gateway가 거부한다.",
      shape: {
        ...commonIncidentId,
        sql: z.string().describe("실행할 select/explain SQL statement (단일 statement만 허용)"),
        maxRows: z.number().int().optional().describe("최대 반환 행 수 (기본 50, 최대 500)"),
      },
    },
  ],
  "code-path-analyst": [
    {
      name: "repo.file.read",
      description: "저장소 내 파일을 읽는다.",
      shape: { ...commonIncidentId, filePath: z.string().describe("레포 루트 기준 상대 경로") },
    },
    {
      name: "repo.search",
      description: "저장소 내 코드를 검색한다.",
      shape: { ...commonIncidentId, query: z.string().describe("검색어 또는 심볼명") },
    },
  ],
  "patch-writer": [
    {
      name: "repo.file.read",
      description: "저장소 내 파일을 읽는다.",
      shape: { ...commonIncidentId, filePath: z.string() },
    },
    {
      name: "repo.file.write",
      description: "저장소 내 파일을 수정한다 (최소 변경 원칙, 관련 모듈 내부로 제한).",
      shape: { ...commonIncidentId, filePath: z.string(), content: z.string() },
    },
    {
      name: "git.diff",
      description: "현재 작업 트리의 diff를 조회한다.",
      shape: { ...commonIncidentId, filePath: z.string().optional() },
    },
  ],
  "test-writer": [
    {
      name: "repo.file.read",
      description: "저장소 내 파일을 읽는다.",
      shape: { ...commonIncidentId, filePath: z.string() },
    },
    {
      name: "repo.file.write",
      description: "테스트 파일을 작성/수정한다.",
      shape: { ...commonIncidentId, filePath: z.string(), content: z.string() },
    },
    {
      name: "test.gradle.run",
      description: "Gradle 테스트를 실행한다.",
      shape: { ...commonIncidentId, testClass: z.string().optional().describe("특정 테스트 클래스만 실행 (선택)") },
    },
  ],
  "risk-reviewer": [
    {
      name: "repo.file.read",
      description: "저장소 내 파일을 읽는다.",
      shape: { ...commonIncidentId, filePath: z.string() },
    },
    {
      name: "github.diff.get",
      description: "특정 commit의 변경 파일/diff를 조회한다.",
      shape: { ...commonIncidentId, owner: z.string(), repo: z.string(), sha: z.string() },
    },
    {
      name: "git.diff",
      description: "현재 작업 트리의 diff를 조회한다.",
      shape: { ...commonIncidentId, filePath: z.string().optional() },
    },
  ],
  "incident-reporter": [
    {
      name: "slack.thread.post",
      description: "Slack thread에 보고 메시지를 게시한다.",
      shape: { ...commonIncidentId, channel: z.string(), message: z.string() },
    },
    {
      name: "slack.approval.request",
      description: "운영 조치에 대한 승인을 Slack으로 요청한다.",
      shape: { ...commonIncidentId, channel: z.string(), message: z.string(), approvalType: z.string() },
    },
  ],
  "remediation-agent": [
    {
      name: "k8s.deployments.get_status",
      description: "K8s Deployment 상태를 조회한다.",
      shape: { ...commonIncidentId, namespace: z.string().optional(), deploymentName: z.string().optional() },
    },
    {
      name: "k8s.deployments.request_rollout_restart",
      description: "K8s Deployment rollout restart를 요청한다 (승인 필요, 승인 검증은 MVP4 전까지 항상 거부됨).",
      shape: { ...commonIncidentId, namespace: z.string().optional(), deploymentName: z.string() },
    },
    {
      name: "k8s.deployments.request_rollback",
      description: "K8s Deployment rollback을 요청한다 (승인 필요, 승인 검증은 MVP4 전까지 항상 거부됨).",
      shape: { ...commonIncidentId, namespace: z.string().optional(), deploymentName: z.string() },
    },
  ],
};
