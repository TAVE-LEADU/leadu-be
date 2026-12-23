# leadu-be

### 기술 스택
- Java 17
- Spring Boot 4.2.0
- Spring Data JPA
- Spring Security / OAuth2
- Gradle
- PostgreSQL 17
- Docker Compose

### 로컬 개발 환경 설정

**1. 사전 준비**
- JDK 17
- Docker Desktop

PostgreSQL은 Docker로 실행하므로 별도로 설치할 필요 없음.

**2. 환경변수 설정**

프로젝트 루트의 `.env.example`을 복사하여 `.env` 생성

```bash
cp .env.example .env
```

`DB_PASSWORD`는 개인 로컬 개발 환경에 맞게 설정

※ `.env`는 Git에 커밋하지 않음

**3. PostgreSQL 실행**

Docker Desktop 실행 후 프로젝트 루트에서 다음 명령어 실행

```bash
docker compose up -d
docker compose ps
```

컨테이너 상태가 `healthy`인지 확인

**4. Spring Boot 실행**

IntelliJ에서 `LeaduBackendApplication` 실행 또는 다음 명령어 사용

```bash
./gradlew bootRun
```

- 서버: `localhost:8080`
- DB: `localhost:5432`
- DB 이름: `leadu`
- API 문서(Swagger): `localhost:8080/swagger-ui/index.html`
  - 로그인이 필요한 API는 우측 상단 `Authorize`에 Access Token 입력 후 호출

**5. 빌드 및 테스트**

```bash
./gradlew clean build
```

**6. PostgreSQL 종료**

```bash
docker compose down
```

Docker Volume을 사용하므로 컨테이너 종료 후에도 데이터 유지

### 개발 가이드

- [API 응답 및 예외 처리 컨벤션](docs/api-convention.md)
- [공통 AI 개발 지침](AGENTS.md)

### 브랜치 전략
| 브랜치 | 용도 |
| --- | --- |
| `main` | 시연, 배포용. 항상 동작하는 상태 유지, 직접 push 금지 |
| `develop` | 기본 브랜치. 기능 PR이 모이는 곳 |
| `feat/{도메인}-{설명}` | 기능 개발 (예: `feat/assignment-publish`) |
| `fix/{도메인}-{설명}` | 버그 수정 (예: `fix/submission-late-check`) |
| `chore/{설명}` | 설정, 의존성, 기타 작업 (예: `chore/local-env-setup`) |

### 커밋 컨벤션
| 타입 | 설명 |
| --- | --- |
| `feat` | 새 기능 추가 |
| `fix` | 버그 수정 |
| `refactor` | 동작 변화 없는 코드 개선 |
| `chore` | 빌드, 설정, 의존성 변경 |
| `docs` | 문서 수정 |
| `test` | 테스트 코드 추가·수정 |

```
feat: 과제 공개 API 추가
fix: 지각 제출 판정 오류 수정
```
