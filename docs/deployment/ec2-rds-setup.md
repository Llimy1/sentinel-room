# EC2 + RDS 배포 인프라 구성 가이드

Sentinel Room을 로컬이 아니라 실제 AWS에 올리기 위한 최소 구성. `sentinel` IAM(read-only)으로는 생성 불가 — 관리자 권한 계정으로 진행할 것.

## 실제 구성 결과 (2026-07-10, 세션 7)

아래 가이드대로 진행됐지만 실제로는 몇 가지가 다르게 생성됐음 — 다음에 참고할 것:

- **RDS 마스터 유저**: `sentinel`이 아니라 콘솔 기본값 `postgres` 그대로 생성됨
- **Initial database name**: 안 넣고 생성돼서 `sentinel_room` DB가 없었음 — `postgres` DB로 접속해서 `CREATE DATABASE sentinel_room;`을 수동으로 실행해야 했음
- **AMI**: Amazon Linux 2023이 아니라 **Ubuntu 26.04**로 생성됨 — 기본 SSH 유저는 `ec2-user`가 아니라 `ubuntu`, Java 설치도 `dnf`가 아니라 `apt-get install openjdk-21-jre-headless`
- **Key pair**: 새로 안 만들고 기존 `deci-duel` 프로젝트 키(`~/dev/pem/deci-duel.pem`)를 재사용
- **8081 인바운드 규칙**: 최초 EC2 생성 시 빠뜨려서, 배포까지 성공했는데 외부에서 접속이 안 되는 문제로 나중에 따로 추가함
- **실제 Elastic IP**: `43.200.201.167`, **실제 RDS 엔드포인트**: `database-1.cjo0ewyquxaw.ap-northeast-2.rds.amazonaws.com`
- **CI/CD 배포**는 개인 로그인 키가 아니라 별도 생성한 `sentinel-room-deploy` 키로 진행(`EC2_DEPLOY_KEY`/`EC2_HOST` GitHub Secrets), `ubuntu` 계정에 `systemctl restart/status sentinel-room`만 허용하는 범위 제한 sudo 규칙 추가

## 예상 비용 (ap-northeast-2, 서울 리전 기준, 월 단가 대략치)

| 리소스 | 스펙 | 대략 비용 |
|---|---|---|
| EC2 | t3.micro (2 vCPU, 1GB) | 프리티어 대상이면 무료(750시간/월), 아니면 시간당 $0.0116 → 월 ~$8.5 |
| EC2 EBS | gp3 20GB | 월 ~$1.6 |
| Elastic IP | EC2에 연결돼 있는 동안 | 무료 (연결 안 된 상태로 두면 시간당 과금되니 주의) |
| RDS | db.t3.micro, PostgreSQL, 단일 AZ | 프리티어 대상이면 무료(750시간/월), 아니면 시간당 $0.021 → 월 ~$15 |
| RDS 스토리지 | gp3 20GB | 월 ~$2.3 |

프리티어 대상이 아니라면 합쳐서 **월 $25~30 정도**. 이 계정은 이미 다른 프로젝트(`deci-duel-db` 등)가 있어서 프리티어가 이미 소진됐을 수 있음 — AWS 콘솔 우측 상단 계정 → Billing → Free tier에서 실제 잔여 여부 확인 권장.

---

## Phase 1 — RDS (PostgreSQL) 생성

콘솔: RDS → **Create database**

1. **Engine options**: PostgreSQL, 가장 최신 안정 버전(16.x 계열 중 최신) 선택
2. **Templates**: Free tier (프리티어 대상이면) 또는 Dev/Test
3. **Settings**:
   - DB instance identifier: `sentinel-room-db`
   - Master username: `sentinel`
   - Master password: 직접 생성(관리 도구에 저장해둘 것, 나중에 EC2 환경변수로 다시 넣어야 함)
4. **Instance configuration**: `db.t3.micro`
5. **Storage**: gp3, 20GiB, 스토리지 자동 확장은 꺼두는 걸 권장(예상치 못한 과금 방지)
6. **Connectivity**:
   - VPC: 기본(default) VPC
   - **Public access: No** (반드시 — EC2를 통해서만 접근하게 할 것)
   - VPC security group: **Create new**, 이름 `sentinel-room-rds-sg` (규칙은 Phase 3에서 EC2 SG 만든 뒤에 채움)
   - Availability Zone: 아무거나(단일 AZ)
7. **Additional configuration**:
   - Initial database name: `sentinel_room`
   - Backup: 기본값(7일) 유지해도 되고, 비용 아끼려면 1일로 낮춰도 됨
8. **Create database** 클릭 — 생성에 몇 분 걸림

생성 완료 후 RDS 콘솔에서 **엔드포인트 주소**를 기록해둘 것(예: `sentinel-room-db.xxxxxxxxxx.ap-northeast-2.rds.amazonaws.com`).

---

## Phase 2 — EC2 인스턴스 생성

콘솔: EC2 → **Launch instance**

1. **Name**: `sentinel-room-app`
2. **AMI**: Amazon Linux 2023 (최신)
3. **Instance type**: `t3.micro`
4. **Key pair**: 새로 생성, 이름 `sentinel-room-key`, `.pem` 파일 다운로드 후 안전한 곳에 보관(`chmod 400`)
5. **Network settings**:
   - VPC: RDS와 **같은 default VPC**
   - **Create security group**, 이름 `sentinel-room-ec2-sg`
   - 인바운드 규칙:
     - SSH(22) — Source: **My IP**(본인 IP만, `0.0.0.0/0` 금지)
     - Custom TCP(8081) — Source: `0.0.0.0/0` (앱 포트, 나중에 필요하면 좁힐 것)
6. **Storage**: 20GiB gp3 (기본값)
7. **Launch instance**

### Elastic IP 할당 (고정 IP 필요 — 나중에 GitHub Actions 배포 대상, Slack 콜백 URL로 쓰임)

EC2 콘솔 → **Elastic IPs** → **Allocate Elastic IP address** → 할당된 IP 선택 → **Actions → Associate Elastic IP address** → 방금 만든 `sentinel-room-app` 인스턴스에 연결

---

## Phase 3 — RDS 보안 그룹에 EC2 접근 허용

RDS 콘솔 → `sentinel-room-rds-sg` 선택 → **Inbound rules → Edit inbound rules**

- Type: PostgreSQL(5432)
- Source: **Custom** → `sentinel-room-ec2-sg`를 검색해서 선택 (IP가 아니라 보안 그룹 자체를 소스로 지정 — EC2가 재시작돼서 IP가 바뀌어도 계속 유효함)

---

## Phase 4 — EC2 초기 설정 (SSH 접속 후)

```bash
ssh -i sentinel-room-key.pem ec2-user@<Elastic IP>

# Java 21 설치
sudo dnf install -y java-21-amazon-corretto

# 설치 확인
java -version   # openjdk 21...

# RDS 연결 테스트 (psql 클라이언트 설치)
sudo dnf install -y postgresql15
psql -h <RDS 엔드포인트> -U sentinel -d sentinel_room -p 5432
# 비밀번호 입력하면 접속되면 성공, timeout이면 보안그룹 설정 재확인
```

## Phase 5 — systemd 서비스로 앱 실행 준비 (CI/CD가 재시작시킬 대상)

```bash
sudo mkdir -p /opt/sentinel-room
sudo mkdir -p /etc/sentinel-room
```

`/etc/sentinel-room/app.env` (환경변수, 나중에 GitHub Actions Secrets에서도 동일한 값 필요):
```
SENTINEL_DATABASE_URL=jdbc:postgresql://<RDS 엔드포인트>:5432/sentinel_room
SENTINEL_DATABASE_USERNAME=sentinel
SENTINEL_DATABASE_PASSWORD=<RDS 생성 시 설정한 비밀번호>
SENTINEL_API_PORT=8081
SENTINEL_SLACK_WEBHOOK_URL=<기존 webhook URL>
SENTINEL_AWS_REGION=ap-northeast-2
SENTINEL_GITHUB_TOKEN=<로테이션된 새 토큰>
SPRING_PROFILES_ACTIVE=prod
```

`/etc/systemd/system/sentinel-room.service`:
```ini
[Unit]
Description=Sentinel Room MCP Gateway
After=network.target

[Service]
Type=simple
EnvironmentFile=/etc/sentinel-room/app.env
ExecStart=/usr/bin/java -jar /opt/sentinel-room/app.jar
Restart=on-failure
User=ec2-user

[Install]
WantedBy=multi-user.target
```

이 단계까지는 jar 파일이 아직 없어서 서비스를 바로 켤 순 없음 — jar를 올리고 `sudo systemctl daemon-reload && sudo systemctl enable --now sentinel-room`까지는 CI/CD(GitHub Actions) 연동 단계에서 자동화 예정.

---

## 완료 후 확인할 것

- [ ] RDS 엔드포인트 확인 및 기록
- [ ] EC2 Elastic IP 확인 및 기록
- [ ] EC2 → RDS 연결 테스트(`psql`) 성공
- [ ] Java 21 설치 확인
- [ ] `.pem` 키 파일 안전하게 보관(분실 시 재발급 불가, 인스턴스 재생성 필요)

다 되면 알려주시면 GitHub Actions CI/CD 연동으로 넘어가겠습니다.
