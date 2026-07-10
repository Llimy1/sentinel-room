# Sentinel Room Agent Bootstrap

이 레포는 Obsidian `Engineering Conventions/Project Registry.md`(Project Registry)에 등록된 **Sentinel Room** 프로젝트에 속한다.

시작 시 `Engineering Conventions/AGENTS.md Template.md`의 `템플릿 본문` :: "Project Bootstrap" 절차를 그대로 따른다 — 레지스트리 조회 → Obsidian 읽기 → 시작 핸드셰이크(`BOOTSTRAP_LOADED`) 보고 → 컨텍스트 우선순위 적용. 핸드셰이크 형식, 컨텍스트 우선순위, Learning-First, Verification, Multi-Agent 규칙, Measurement Log 스키마는 그 템플릿 한 곳에만 정의되어 있으므로 여기서 다시 쓰지 않는다.

작업 시작 전 Obsidian MCP로 순서대로 읽을 것:

1. `Engineering Conventions/General Conventions.md`
2. `Engineering Conventions/AGENTS.md Template.md` :: 템플릿 본문
3. `Projects/Sentinel Room/Sentinel Room.md` — 홈 노트, 다음 세션 시작점
4. `Projects/Sentinel Room/Context/프로젝트 정의.md` — 왜/무엇을 만드는지, MVP 1~4차 로드맵, 기술 스택
5. `Projects/Sentinel Room/Context/Claude Code 메인 프롬프트.md`
6. `Projects/Sentinel Room/Context/Codex 실행 프롬프트.md`
7. `Projects/Sentinel Room/Context/MCP 에이전트 정책 프롬프트.md`
8. `Projects/Sentinel Room/Project Implementation Checklist.md` (전체 경로로 지정할 것 — `Projects/ADO Control Room/`에도 동명 파일이 있어 짧은 이름만으로는 모호함)

이 레포는 아직 소스 코드가 없는 빈 상태다 (2026-07-09 `git init`만 됨, 원격 없음). 구현은 `Project Implementation Checklist.md`의 MVP 1차 항목부터 순서대로 진행한다.

기술 스택: Java 21 + Spring Boot 3.5.x, Gradle Groovy DSL, Spring MVC + Virtual Thread(WebFlux 미사용), Spring Data JPA + Lombok + Flyway + PostgreSQL, RestClient, 에러 응답은 RFC 7807 ProblemDetail, 테스트는 JUnit5 + Mockito + Testcontainers. 배경/이유는 `Context/프로젝트 정의.md`의 "기술 스택" 절 참고 — 언어는 최초 Kotlin으로 검토했다가 ADO Platform과 통일하기 위해 Java로 확정했다.

Context priority:

1. `Projects/Sentinel Room/Context/*` (프로젝트 정의, 시스템 프롬프트 3종)
2. `Projects/Sentinel Room/Project Implementation Checklist.md`
3. 레포 로컬 문서 (`docs/*.md` 등, 생기면)
4. 기존 코드

Obsidian MCP를 쓸 수 없으면 멈추고 사용자에게 알린다. 규칙이 충돌하면 멈추고 사용자에게 묻는다. 추측으로 진행하지 않는다.

세션을 마칠 때: [[General Conventions]]의 일일 이월 체크리스트 규칙대로 `Project Implementation Checklist.md`의 오늘 날짜 헤딩을 갱신하고, `AGENTS.md Template.md`의 Measurement Log 스키마로 `Projects/Sentinel Room/Portfolio/Measurement Log.md`에 이번 세션 기록을 남긴다.
