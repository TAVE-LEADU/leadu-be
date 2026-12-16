# API 응답 및 예외 처리 컨벤션

## 1. 공통 클래스

기본 패키지: `com.leadu.leadu_backend`

```text
global/
├── response/
│   ├── ApiResponse.java
│   └── ErrorResponse.java
└── exception/
    ├── ErrorCode.java
    ├── BusinessException.java
    └── GlobalExceptionHandler.java
```

## 2. API 응답 형식

성공과 실패는 HTTP 상태 코드로 구분하며, 각각 `ApiResponse<T>`와 `ErrorResponse`를 사용한다.

### 성공 응답

HTTP 200 OK

```json
{
  "data": {
    "studyId": 1,
    "title": "CS 스터디"
  }
}
```

컨트롤러에서 응답 DTO를 `ApiResponse.ok(data)`로 감싸 반환한다.

```java
return ApiResponse.ok(response);
```

200 OK는 `ResponseEntity`를 생략할 수 있다. 상태 코드나 헤더를 직접 지정해야 하는 경우 `ResponseEntity` 등을 사용한다.

```java
// 201 Created
return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(response));

// 204 No Content
return ResponseEntity.noContent().build();
```

204 응답, OAuth2 리다이렉트, 파일 다운로드 등 일반 JSON API가 아닌 응답에는 공통 래퍼를 적용하지 않는다.

### 실패 응답

HTTP 404 Not Found (도메인 에러 코드 예시)

```json
{
  "code": "STUDY_NOT_FOUND",
  "message": "스터디를 찾을 수 없습니다."
}
```

실패 응답은 `ErrorResponse` 형식으로 통일하는 것을 원칙으로 한다. HTTP 상태 코드는 오류 상황에 맞게 반환한다.

## 3. 에러 코드 및 비즈니스 예외

- 에러 코드는 단일 `ErrorCode` Enum에서 통합 관리한다.
- 도메인별로 주석을 구분하고, `UPPER_SNAKE_CASE`로 작성한다.
- 각 담당자는 기능 구현 시 필요한 에러 코드만 추가한다.

현재 공통 에러 코드:

| 코드 | HTTP 상태 | 메시지 |
|---|---|---|
| `INVALID_REQUEST` | 400 | 잘못된 요청입니다. |
| `INTERNAL_SERVER_ERROR` | 500 | 서버 내부 오류가 발생했습니다. |

비즈니스 예외는 `BusinessException`을 사용한다. 예외 응답을 각 컨트롤러에서 직접 구성하지 않는다.

예를 들어 스터디 조회 기능을 구현한다면 `ErrorCode`에 다음 항목을 추가한다. (현재 구현된 코드는 아님.)

```java
// Study
STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "스터디를 찾을 수 없습니다.")
```

```java
// 기본 메시지 사용
throw new BusinessException(ErrorCode.STUDY_NOT_FOUND);

// 커스텀 메시지 사용
throw new BusinessException(ErrorCode.INVALID_REQUEST, "스터디 기간이 올바르지 않습니다.");
```

커스텀 메시지는 클라이언트에 공개해도 되는 내용만 사용한다. 비즈니스 에러 코드를 추가할 때 `GlobalExceptionHandler`를 별도로 수정할 필요는 없다.

## 4. 전역 예외 처리

`GlobalExceptionHandler`에서 다음과 같이 처리한다.

| 처리 대상 | HTTP 상태 | 응답 코드 |
|---|---|---|
| `BusinessException` | 지정된 ErrorCode의 상태 | 지정된 ErrorCode 이름 |
| `@Valid` 검증 실패, 요청 본문 변환 실패, 필수 요청 파라미터 누락, 요청 파라미터 타입 불일치 | 400 | `INVALID_REQUEST` |
| 그 외 Spring의 `org.springframework.web.ErrorResponse` 구현 예외 | Spring이 정의한 상태 및 헤더 유지 | `HTTP_{상태 코드}` (예: `HTTP_405`) |
| 그 외 예외 | 500 | `INTERNAL_SERVER_ERROR` |
| 인증·인가 예외 | Spring Security에 위임 | `UNAUTHORIZED`, `INVALID_ACCESS_TOKEN`, `FORBIDDEN` 등 |

예상하지 못한 서버 오류 및 위 기본 처리 분기의 MVC 5xx 예외는 `@Slf4j`를 통해 서버 로그에 기록한다. 내부 예외 메시지나 스택 트레이스는 클라이언트에 노출하지 않는다.

## 5. 참고 및 추후 보완

- 별도로 처리하지 않은 예외 중 Spring의 `ErrorResponse` 인터페이스를 구현하지 않는 예외는 본래의 HTTP 상태와 관계없이 500으로 처리될 수 있다. 개발 및 테스트 과정에서 필요한 예외 처리와 에러 코드를 추가한다.
- 기본 MVC 오류의 `HTTP_{상태 코드}`는 `ErrorCode` Enum에 등록되지 않은 코드일 수 있다.
- Spring Security의 일반 API 인증·인가 오류도 `ErrorResponse` 형식으로 반환한다.
- CORS 필터의 거부 응답 및 OAuth2 리다이렉트는 공통 JSON 응답 형식의 예외로 처리한다.
- 인증 관련 상세 정책 및 연동 방법은 [auth.md](auth.md)를 참고한다.
- Validation 오류의 필드별 상세 메시지는 필요 시 추가한다.
