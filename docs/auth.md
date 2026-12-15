# 인증 및 Leader 연동 가이드

현재 구현 범위: 스터디장 Google 로그인, 자동 회원 등록, 토큰 발급·재발급, 내 정보 조회, 로그아웃. 스터디원 PIN 인증 및 회원 탈퇴는 추후 구현한다.

## 1. 로컬 개발 환경

프로젝트 루트의 `.env`에 기존 DB 설정과 함께 아래 값을 설정한다. 실제 비밀값은 커밋하지 않는다.

```dotenv
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
JWT_SECRET=
AUTH_COOKIE_SECURE=false
FRONTEND_ORIGIN=http://localhost:5173
```

- Google OAuth 클라이언트 유형: 웹 애플리케이션. 승인된 리디렉션 URI: `http://localhost:8080/api/auth/oauth2/code/google`.
- `JWT_SECRET`: `openssl rand -base64 32`로 생성한 Base64 문자열 사용.
- `AUTH_COOKIE_SECURE` 기본값은 `true`이며, 로컬 HTTP 환경에서만 `false`로 설정한다.
- `FRONTEND_ORIGIN` 기본값은 `http://localhost:5173`이다. 경로 및 마지막 `/` 없이 지정한다.

```bash
docker compose up -d
./gradlew bootRun
```

로컬 BE: `http://localhost:8080`, PostgreSQL: 5432, Redis: 6379.

## 2. 인증 API

| Method | URL | 인증 정보 | 정상 응답 |
| --- | --- | --- | --- |
| GET | `/api/auth/oauth2/authorization/google` | 없음 | Google 로그인으로 이동 (302) |
| GET | `/api/auth/oauth2/code/google` | Google OAuth2 콜백 | RT 쿠키 발급 및 FE 이동 (302) |
| POST | `/api/auth/refresh` | RT 쿠키 | 200, AT 반환 |
| GET | `/api/leaders/me` | Bearer AT | 200, 내 정보 반환 |
| POST | `/api/auth/logout` | RT 쿠키 (선택) | 204, 쿠키 삭제 |

`refresh`, `logout`, `me`는 Request Body가 없다. 성공 JSON은 `data`로 감싸며, 302 및 204 응답은 공통 래퍼를 적용하지 않는다.

**POST `/api/auth/refresh`**

```json
{"data":{"accessToken":"<accessToken>"}}
```

**GET `/api/leaders/me`**

```json
{"data":{"id":1,"name":"홍길동","email":"example@gmail.com"}}
```

### 주요 에러 코드

| HTTP | code | 상황 |
| --- | --- | --- |
| 401 | `UNAUTHORIZED` | 일반 API 인증 정보 없음 |
| 401 | `INVALID_ACCESS_TOKEN` | AT 만료 또는 무효 |
| 401 | `INVALID_REFRESH_TOKEN` | RT 누락, 만료 또는 무효 |
| 403 | `FORBIDDEN` | 권한 부족, 쿠키 API의 Origin 검증 실패 등 |
| 404 | `LEADER_NOT_FOUND` | 회원 정보 없음 |

실패 JSON 예시: `{"code":"UNAUTHORIZED","message":"인증이 필요합니다."}`. CORS 거부 응답은 Spring 기본 동작을 유지하며 OAuth2 결과는 리다이렉트로 처리한다.

## 3. FE 연동

1. Google 로그인 버튼에서 브라우저를 BE의 `/api/auth/oauth2/authorization/google`로 이동시킨다(fetch/Axios 호출 아님).
2. BE는 Google 인증 완료 후 최초 회원 등록 또는 이름·이메일 동기화를 수행하고 RT 쿠키를 설정한다.
3. FE 콜백으로 이동한다. 현재 성공 경로는 `/auth/callback`, 실패 경로는 `/auth/callback?error=google_login_failed`이다. 실제 FE 라우팅과 협의하여 확정한다.
4. 성공 시 `/api/auth/refresh`를 호출하고 AT를 FE 메모리에 보관한 뒤 `/api/leaders/me`를 호출한다. 실패 시 로그인 실패 UI를 처리한다.

```javascript
// 예시: 로컬 개발 환경, Axios 사용
const authApi = axios.create({
  baseURL: 'http://localhost:8080',
  withCredentials: true,
});

let accessToken = null;

async function refresh() {
  const { data } = await authApi.post('/api/auth/refresh');
  accessToken = data.data.accessToken;
}

async function getMe() {
  const { data } = await authApi.get('/api/leaders/me', {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  return data.data;
}

async function logout() {
  await authApi.post('/api/auth/logout');
  accessToken = null;
}
```

- RT는 HttpOnly 쿠키이므로 JS에서 읽거나 별도로 저장하지 않는다. `withCredentials: true` (fetch는 `credentials: 'include'`)를 사용한다.
- `refresh`, `logout` 요청에 AT를 첨부하지 않는다. 만료된 AT가 있으면 JWT 필터에서 요청이 거부될 수 있다.
- 새로고침 시 메모리의 AT가 사라지므로 `refresh`를 호출하여 인증 상태를 복구한다.
- 일반 API의 401 인증 오류 발생 시 `refresh`를 한 번 시도하고 성공하면 원래 요청을 재시도한다. 여러 요청이 동시에 실패할 경우 재발급 요청을 하나로 합치는 것을 권장한다.
- `INVALID_REFRESH_TOKEN`이면 AT 및 로그인 상태를 초기화하고 Google 재로그인을 안내한다. 재발급 API 자체에 재시도 인터셉터를 적용하여 무한 반복하지 않도록 한다.
- 로그아웃 성공(204) 후 FE 메모리 및 사용자 상태를 초기화한다.

## 4. BE 개발 가이드

인증이 필요한 일반 API에서는 `@CurrentLeaderId`로 검증된 JWT의 `sub`를 `Long`으로 전달받는다.

```java
import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;

@GetMapping("/me")
public ApiResponse<LeaderResponse> getMyInfo(
        @CurrentLeaderId Long leaderId
) {
    return ApiResponse.ok(leaderService.getMyInfo(leaderId));
}
```

- `/api/**`는 기본적으로 JWT 인증을 요구한다. 공개 API 추가 시 `SecurityConfig`의 인가 정책을 검토한다.
- `leaderId`는 가입 계정의 ID이며 특정 스터디의 운영 권한을 의미하지 않는다. 스터디 접근·수정 권한은 해당 도메인에서 검증한다.
- `leader` 테이블의 PK는 `id`이며, `google_id`(UNIQUE), `name`, `email`, `created_at`, `updated_at`을 관리한다.
- 스터디원 PIN 인증 추가 시 사용자 유형 구분, 토큰 발급·검증 및 스터디장 전용 API 인가를 먼저 설계한다. 현재 `@CurrentLeaderId`는 스터디장 토큰만 존재한다는 전제이다.

## 5. 토큰 및 보안 정책

| 항목 | AT | RT |
| --- | --- | --- |
| 형식 | HS256 JWT | 32바이트 난수의 Base64URL 문자열 |
| 유효 기간 | 30분 (검증 시 기본 60초 허용 오차) | 14일 |
| 저장 | FE 메모리 | HttpOnly 쿠키 / Redis 해시 |
| 전송 | Authorization 헤더 | 쿠키 자동 전송 |

- Redis: `refresh:{SHA-256(token)}` → Leader ID, TTL 14일. 재발급 시 RT 교체 및 TTL 연장을 하지 않는다.
- 쿠키: `refreshToken`, `Path=/api/auth`, `SameSite=Lax`, `HttpOnly`, 배포 시 `Secure`.
- 동일 브라우저에서 Google 재로그인 시 전달된 기존 RT를 삭제하고 새 RT를 발급한다. 다른 브라우저의 RT는 유지한다.
- 로그아웃은 현재 RT와 쿠키를 삭제한다. 이미 발급된 AT는 별도로 폐기하지 않으므로 만료까지 유효할 수 있다. RT 만료 직전에 발급된 AT도 자체 만료까지 유효할 수 있다.
- OAuth2는 임시 HTTP 세션을 사용하고 로그인 성공 후 정리한다. 일반 API는 무상태 JWT 인증을 사용한다.
- CORS는 지정된 FE Origin만 허용한다. 쿠키 기반 `refresh`, `logout`은 Origin을 검증해 CSRF를 방어한다. 추가 쿠키 인증 API는 별도 CSRF 방어가 필요하다.
- 배포 시 HTTPS 및 SameSite=Lax와 호환되는 FE/BE 도메인 구성을 확인한다.

## 6. 검증 및 남은 사항

로컬에서 Google 로그인·콜백, AT/RT 발급 및 만료, 로그아웃, JWT 필수 Claim 검증, 내 정보 조회, 브라우저 쿠키 자동 전송 및 새로고침 후 인증 복구를 확인했다.

Redis 장애 시 로그인 실패 처리와 내부 ERROR 디스패치는 코드를 보완했으나 강제 장애 테스트는 생략했다. 실제 FE 콜백 경로 및 배포 환경 연동은 추후 확인한다.
