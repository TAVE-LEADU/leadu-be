# LeadU 백엔드 개발 지침

## 작업 기준

- **명세 준수**: 기능명세서, API 명세서, ERD 및 기존 코드를 기준으로 구현한다. 명세가 불명확하거나 충돌하면 사용자에게 확인한다.
- **개발 문서**: 실행 방법과 Git 컨벤션은 [README.md](README.md), API 응답 및 예외 처리 규칙은 [api-convention.md](docs/api-convention.md)를 따른다.

## 기술 스택

- Java 17, Spring Boot, Gradle (Groovy)
- Spring Data JPA, PostgreSQL, Lombok
- Docker Compose (로컬 DB)
- Spring Security, OAuth2 Client, OAuth2 Resource Server, JWT
- Redis (Refresh Token 관리)

의존성과 버전은 `build.gradle`을 기준으로 한다.

## 패키지 구조

**도메인형 패키지 구조**를 사용한다. 기능별로 도메인을 분리하고, 각 도메인 내부에서 계층별 패키지를 관리한다.

```text
com.leadu.leadu_backend/
├── domain/
│   ├── study/                  # 예시
│   │   ├── controller/
│   │   │   └── StudyController.java
│   │   ├── service/
│   │   │   └── StudyService.java
│   │   ├── repository/
│   │   │   └── StudyRepository.java
│   │   ├── entity/
│   │   │   └── Study.java
│   │   └── dto/
│   │       ├── StudyRequest.java
│   │       └── StudyResponse.java
│   └── user/                   # 예시
├── global/
│   ├── response/
│   │   ├── ApiResponse.java
│   │   └── ErrorResponse.java
│   └── exception/
│       ├── ErrorCode.java
│       ├── BusinessException.java
│       └── GlobalExceptionHandler.java
└── LeaduBackendApplication.java
```

| 패키지 | 역할 |
|---|---|
| `controller` | HTTP 요청 처리, 입력값 검증, 응답 반환 |
| `service` | 비즈니스 로직 처리 |
| `repository` | 데이터 조회 및 저장 |
| `entity` | JPA 엔티티 |
| `dto` | 요청 및 응답 등 데이터 전달 객체 |
| `global` | 여러 도메인에서 공통으로 사용하는 코드 |

- 도메인 전용 코드는 해당 도메인 내부에 배치한다.
- 실제 기능에 필요한 패키지와 클래스만 생성한다. 위 구조는 예시이며 빈 패키지를 미리 생성하지 않는다.

## 코드 작성 규칙

- **API 응답**: `ApiResponse`와 `ErrorResponse`를 사용한다. 상세 규칙은 [api-convention.md](docs/api-convention.md)를 따른다.
- **예외 처리**: 비즈니스 예외는 `ErrorCode`와 `BusinessException`을 사용한다. 도메인별 에러 코드도 단일 `ErrorCode` Enum에서 관리한다.
- **로깅**: `@Slf4j`를 사용한다. `System.out.println()`을 남기지 않는다.
- **코드 스타일**: 기존 코드의 네이밍과 구현 방식을 따르며 불필요한 추상화, 중복 및 미사용 코드를 지양한다.

## 변경 범위 및 보안

- **변경 범위**: 요청과 관련된 코드만 수정하고 다른 팀원의 변경 사항을 삭제하거나 덮어쓰지 않는다.
- **사전 승인**: API 계약, DB 스키마, 공통 코드, 의존성, 환경 및 보안 설정 변경이 필요하면 이유와 영향 범위를 설명하고 승인받는다.
- **인증·인가**: 기존 권한 검증을 임의로 우회하거나 약화하지 않는다.
- **비밀값**: 비밀번호, 토큰, API 키 등은 환경변수로 관리하고 코드, 문서, 응답, 로그에 노출하지 않는다.

## Git

- **컨벤션**: [README.md](README.md)의 브랜치 및 커밋 규칙을 따른다.
- **사전 승인**: 브랜치 변경, 커밋, Push, PR 생성 및 Merge는 사용자 승인 후 수행한다.
- **금지 사항**: `main` 직접 Push, 승인 없는 강제 Git 명령 및 데이터 삭제·초기화를 금지한다.
