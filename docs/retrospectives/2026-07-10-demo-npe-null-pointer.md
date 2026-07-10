# Incident Retrospective — d1747a14-b8f5-42a9-b420-ad26dc4b7dc3

- **서비스 / 환경**: sentinel-room (local)
- **발생 시각**: 2026-07-10 11:55:58 UTC
- **탐지 시각**: 2026-07-10 11:55:58 UTC (발생과 동시 — `GlobalExceptionHandler`가 자동 캡처)
- **해결(PR merge) 시각**: 2026-07-10 13:35:26 UTC (PR [#1](https://github.com/Llimy1/sentinel-room/pull/1))
- **심각도**: HIGH
- **작성자**: Incident Reporter subagent 초안 → Claude Code 정리(이 문서 자체가 MVP4 "장애 회고 초안 생성" 항목의 실제 산출물)

## 요약

`GET /demo/trigger-npe`를 `userName` 파라미터 없이 호출하면 `GreetingService.buildGreeting`이 null guard 없이 `userName.trim()`을 호출해 `NullPointerException`이 발생, HTTP 500으로 응답했다. 이 장애는 MVP3(코드 수정/테스트/PR 초안 자동화) subagent 체인을 실제 데이터로 검증하기 위해 의도적으로 심은 데모 버그다(`DemoErrorController`와 동일한 컨벤션). Code Path Analyst → Patch Writer → Test Writer → Risk Reviewer → Deploy Diff Analyst → Incident Reporter 체인이 전부 실제로 원인 특정, 패치 작성, 테스트, 리뷰, PR 초안 생성, Slack 보고까지 자동 수행했고, 최종 PR merge는 사용자가 직접 검토 후 실행했다(자동 merge는 스코프 밖).

## 타임라인

| 시각 (UTC) | 사건 |
|---|---|
| 11:55:58 | `/demo/trigger-npe` 호출 → NPE 발생, Incident 자동 캡처, Slack 알림 |
| (같은 세션 내) | Code Path Analyst가 `repo.search`+`repo.file.read`로 `GreetingService.buildGreeting` 9번째 줄을 원인으로 정확히 특정 |
| " | Patch Writer가 `repo.file.write`로 null/blank guard 패치를 실제 파일에 적용 |
| " | Test Writer가 `GreetingServiceTests` 3건(정상/null/blank) 작성, `test.gradle.run`으로 실제 실행해 전부 통과 확인 |
| " | Risk Reviewer가 `github.diff.get`으로 실제 커밋 diff 조회 후 API/DB/운영설정/보안 영향 없음, 롤백 불필요로 평가 |
| " | Deploy Diff Analyst가 `github.pr.create_draft`로 실제 draft PR #1 생성 |
| " | Incident Reporter가 Slack 보고 초안 작성 → 사용자 승인 받아 `#test`에 실제 게시 |
| 13:35:26 | 사용자가 PR #1을 직접 검토 후 `main`에 merge |

## 근본 원인

`DemoNpeController.triggerNpe`가 `@RequestParam(required = false)`로 `userName`을 받아 `GreetingService.buildGreeting(userName)`에 그대로 전달하는데, `buildGreeting`이 null 체크 없이 `userName.trim().toUpperCase()`를 호출해서 NPE가 발생했다. 이건 실제 배포 버그가 아니라 MVP3 subagent 체인을 실제 데이터로 검증하기 위해 의도적으로 심은 데모 버그다 — 확실한 사실이며 추측이 아니다(코드/커밋 이력으로 직접 확인됨).

## 영향 범위

- 실제 사용자 영향: 없음(로컬 데모 환경, 프로덕션 트래픽 없음)
- 영향받은 요청 수: 측정 안 됨(수동으로 트리거한 테스트 호출 1건뿐)
- 다운스트림 시스템: 없음(이 컨트롤러는 다른 서비스를 호출하지 않음)

## 탐지는 어떻게 됐나

`GlobalExceptionHandler`가 처리되지 않은 예외를 즉시 잡아 Incident Event로 저장하고 Slack 알림까지 자동으로 보냈다 — 탐지 지연 없음(발생과 동시).

## 대응

- **코드 수정**: `GreetingService.buildGreeting`에 `userName == null || userName.isBlank()`일 때 `IllegalArgumentException`을 던지는 guard 추가. 최소 변경(4줄 추가)으로 기존 정상 동작(대문자 인사말 생성)은 그대로 유지.
- **테스트**: `GreetingServiceTests` 3건 — 정상 이름(happy path), null, blank. 세 경로 모두 `assertEquals`/`assertThrows`로 검증. 전체 스위트도 재실행해 회귀 없음 확인.
- **운영 조치**: 없음. 이 incident는 코드 결함 시나리오였고 K8s/RDS 등 인프라 조치가 필요한 상황이 아니었다(MVP4 승인 흐름은 이 incident가 아니라 별도의 인프라 조치 시나리오로 검증됨).

## 잘된 점

- 자동 감지→분석→패치→테스트→PR까지 전체 체인이 사람 개입 없이 실제 데이터로 완주했다.
- 각 subagent가 근거 없는 부분(예: 실구현 없는 tool을 만났을 때)엔 결론을 지어내지 않고 정직하게 "확인 불가"라고 보고했다 — 이번 incident에서는 모든 tool이 실구현돼 있어서 이 문제가 발생하지 않았지만, 이전 fan-in 실험(세션 3)에서 확인된 패턴이 여기서도 유지됨을 재확인.
- 패치 diff가 실제로 최소 변경(4줄)이었다 — Patch Writer 프롬프트의 "최소 변경 원칙"이 실제로 지켜짐.

## 개선이 필요한 점

- Patch Writer/Test Writer가 여러 tool을 순서대로 호출해야 하는 프롬프트를 한 번에 받으면 정체되는 버그가 있었다(같은 세션에서 발견, 상세는 [[Project Implementation Checklist]] 11번 항목 참고) — 이 incident 자체의 문제는 아니지만 자동화 파이프라인의 신뢰성에 영향을 준다.
- PR merge는 여전히 100% 수동이라, "머지까지의 자동화"는 이 프로젝트의 의도적 경계선(운영 변경은 사람 승인)과 일치하지만, 실제 서비스에서는 CI(빌드/테스트 게이트)가 붙어야 안전하게 자동 머지 후보로 승격 가능 — 지금은 그 CI 연동이 없음.

## 후속 조치 (Action Items)

| 조치 | 담당 | 상태 |
|---|---|---|
| Codex 멀티스텝 프롬프트 정체 버그 — 상위 harness/Codex 쪽에 이슈 리포트 검토 | 보류 | TODO |
| PR merge 전 CI 게이트(빌드/테스트 자동 실행) 연동 | 다음 MVP 후보 | TODO |
| GitHub 토큰 로테이션(세션 로그 노출 건, 이 incident와 별개로 계속 미완료) | 사용자 | TODO |

## 관련 링크

- Incident: `d1747a14-b8f5-42a9-b420-ad26dc4b7dc3`
- PR: https://github.com/Llimy1/sentinel-room/pull/1 (merged)
- audit_log 조회: `SELECT * FROM audit_log WHERE incident_id = 'd1747a14-b8f5-42a9-b420-ad26dc4b7dc3' ORDER BY request_time;`
