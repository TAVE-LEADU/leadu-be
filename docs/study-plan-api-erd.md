# 스터디 계획 API·ERD

2026-12-16 · `feat/study-plan` · F-05~F-15, F-30

## 1. 범위와 원칙

이 문서는 스터디장이 입력한 정보를 임시 저장하고, AI 커리큘럼을 생성·검증·수정·복구하는 흐름만 다룬다. 스터디원 PIN 입장, 과제 공개·제출, 알림과 완주 처리는 다른 도메인이다.

- 인증된 스터디장은 `@CurrentLeaderId Long leaderId`로 식별한다.
- 소유하지 않은 초안·생성 요청·버전은 존재 여부를 노출하지 않고 `404`를 반환한다.
- 성공 JSON은 `ApiResponse<T>`의 `data`로 감싼다.
- 중간 저장은 별도 버튼 없이 단계 이동 시 실행한다.
- 화면 입력은 `study_plan_draft.input_json`에 저장한다. 확정된 AI 입력은 `confirmed_profile_json`과 생성 요청의 스냅샷으로 남긴다.
- 커리큘럼은 수정할 때마다 전체 JSON 스냅샷을 새 버전으로 저장한다. 주차와 과제를 운영 테이블로 분리하는 작업은 스터디 시작 이후 도메인에서 맡는다.
- AI 결과는 결정적 검증을 통과한 경우에만 버전으로 저장한다.

## 2. 상태

### 초안 상태

| 값 | 의미 |
| --- | --- |
| `DRAFT` | B1~B3 작성 중 |
| `PROFILE_CONFIRMED` | B4에서 정규화된 입력을 확인함 |

### 생성 상태

| 값 | 의미 |
| --- | --- |
| `PENDING` | 생성 요청 접수 |
| `RUNNING` | 모델 호출·검증·재시도 중 |
| `SUCCEEDED` | 검증된 버전 생성 완료 |
| `FAILED` | 재시도 후에도 실패 |

### 버전 상태

| 값 | 의미 |
| --- | --- |
| `PROPOSED` | AI 수정 미리보기. 아직 적용하지 않음 |
| `ACTIVE` | 현재 편집·표시하는 버전 |
| `HISTORICAL` | 이전 버전 |
| `DISCARDED` | 취소한 AI 수정안 |

## 3. API 목록

### 3.1 초안과 입력

| 기능 | Method | URL | 성공 |
| --- | --- | --- | --- |
| 중간 저장 | `PUT` | `/api/study-plan-drafts/{draftId}` | 최초 `201`, 수정 `200` |
| 이어하기 조회 | `GET` | `/api/study-plan-drafts/{draftId}` | `200` |
| 자료 추천 | `POST` | `/api/study-plan-drafts/{draftId}/material-recommendations` | `200` |
| AI 보충 질문 | `POST` | `/api/study-plan-drafts/{draftId}/clarifications` | `200` |
| 입력 확인 | `POST` | `/api/study-plan-drafts/{draftId}/confirm` | `200` |

`draftId`는 클라이언트가 UUID로 한 번 생성한다. 저장 요청은 전달된 `input` 전체를 교체한다. 작성 중에는 필드를 생략할 수 있고, 생성에 필요한 필수값은 확인 API에서 검사한다.

#### `PUT /api/study-plan-drafts/{draftId}`

```json
{
  "expectedRevision": 0,
  "currentStep": 2,
  "input": {
    "title": "SQLD 자격증 스터디",
    "field": "CERTIFICATION",
    "level": "BEGINNER",
    "totalWeeks": 6,
    "idea": "6주 안에 SQLD 기출 100문제를 풀이한다",
    "submissionTypes": ["TEXT", "IMAGE", "PDF"],
    "references": [
      {
        "title": "SQL 기본 강의",
        "link": "https://example.com/sql",
        "outline": "SELECT, JOIN, GROUP BY"
      }
    ],
    "clarificationAnswers": []
  }
}
```

```json
{
  "data": {
    "draftId": "f3bc0869-408f-417e-8261-ae89deaab2dd",
    "revision": 1,
    "updatedAt": "2026-12-16T10:00:00+09:00"
  }
}
```

`expectedRevision`이 최신 버전과 다르면 `409 DRAFT_REVISION_CONFLICT`다. 조건부 갱신 결과가 0건인지 확인하여 동시 수정을 막는다.

#### `GET /api/study-plan-drafts/{draftId}`

```json
{
  "data": {
    "draftId": "f3bc0869-408f-417e-8261-ae89deaab2dd",
    "currentStep": 2,
    "revision": 1,
    "status": "DRAFT",
    "input": {},
    "updatedAt": "2026-12-16T10:00:00+09:00"
  }
}
```

#### `POST /api/study-plan-drafts/{draftId}/material-recommendations`

현재 초안의 제목·분야·목표를 사용해 자료가 없을 때만 1~2개를 추천한다. 추천 결과는 자동 저장하지 않는다. 사용자가 선택한 뒤 중간 저장 요청의 `references`에 포함한다.

```json
{"expectedRevision":1}
```

```json
{
  "data": {
    "recommendations": [
      {
        "title": "SQL 기본 공식 문서",
        "link": "https://example.com/sql-docs",
        "reason": "JOIN과 GROUP BY 학습 범위를 확인할 수 있습니다."
      }
    ]
  }
}
```

#### `POST /api/study-plan-drafts/{draftId}/clarifications`

생성에 영향을 주는 누락 정보만 최대 2개 반환한다. 질문이 필요 없으면 빈 배열이다. 답변은 다음 중간 저장 요청의 `clarificationAnswers`에 넣는다.

```json
{"expectedRevision":1}
```

```json
{
  "data": {
    "questions": [
      {
        "id": "weekly-output",
        "question": "매주 반드시 완성해야 하는 결과물이 있나요?",
        "answerType": "TEXT"
      }
    ]
  }
}
```

#### `POST /api/study-plan-drafts/{draftId}/confirm`

최신 revision의 필수 입력을 검사하고 정규화된 `StudyProfile`을 저장한다.

```json
{"expectedRevision":2}
```

```json
{
  "data": {
    "draftId": "f3bc0869-408f-417e-8261-ae89deaab2dd",
    "revision": 2,
    "status": "PROFILE_CONFIRMED",
    "profile": {
      "title": "SQLD 자격증 스터디",
      "field": "CERTIFICATION",
      "goalText": "6주 안에 SQLD 기출 100문제를 풀이한다",
      "startDifficulty": "BEGINNER",
      "totalWeeks": 6,
      "allowedEvidenceFormats": ["TEXT", "IMAGE", "PDF"],
      "sourceUnits": [],
      "goalUnits": []
    }
  }
}
```

### 3.2 커리큘럼 생성

| 기능 | Method | URL | 성공 |
| --- | --- | --- | --- |
| 생성 요청 | `POST` | `/api/study-plan-drafts/{draftId}/generations` | `202` |
| 상태·결과 조회 | `GET` | `/api/study-plan-drafts/{draftId}/generations/{generationId}` | `200` |

#### `POST /api/study-plan-drafts/{draftId}/generations`

```json
{"draftRevision":2}
```

```json
{
  "data": {
    "generationId": "f94ba2f8-700a-4c0c-a1b7-1494a4014eb3",
    "draftRevision": 2,
    "status": "PENDING"
  }
}
```

서버는 확인된 profile을 정규화하여 `input_snapshot_json`에 저장한 뒤 `202`를 반환한다. 이후 초안이 바뀌어도 접수한 요청의 입력은 변하지 않는다.

#### `GET /api/study-plan-drafts/{draftId}/generations/{generationId}`

`PENDING`, `RUNNING`에서는 상태만 반환한다. 작업 실패도 HTTP `200`의 작업 상태로 표현한다.

```json
{
  "data": {
    "generationId": "f94ba2f8-700a-4c0c-a1b7-1494a4014eb3",
    "draftRevision": 2,
    "status": "SUCCEEDED",
    "versionId": "2d64805b-4326-4b52-8765-474701d99fe1",
    "versionNumber": 1,
    "preview": {
      "finalGoal": "SQLD 기출 100문제 풀이 완료",
      "weeks": []
    }
  }
}
```

```json
{
  "data": {
    "generationId": "f94ba2f8-700a-4c0c-a1b7-1494a4014eb3",
    "draftRevision": 2,
    "status": "FAILED",
    "failure": {
      "code": "CURRICULUM_VALIDATION_FAILED",
      "message": "계획을 생성하지 못했습니다. 입력을 확인한 뒤 다시 시도해주세요."
    }
  }
}
```

생성 알고리즘은 전체 주차 개요를 먼저 검증하고, 통과한 개요로 주차 상세를 만든다. 개요 오류는 개요를 한 번, 상세 오류는 실패 주차만 한 번 재생성한다. 재시도 후 실패하면 버전을 만들지 않는다.

### 3.3 수정과 버전 관리

| 기능 | Method | URL | 성공 |
| --- | --- | --- | --- |
| 버전 목록 | `GET` | `/api/study-plan-drafts/{draftId}/versions` | `200` |
| 직접 수정·순서 변경 | `POST` | `/api/study-plan-drafts/{draftId}/versions` | `201` |
| 자연어 수정 요청 | `POST` | `/api/study-plan-drafts/{draftId}/versions/{versionId}/ai-revisions` | `202` |
| 제안 버전 적용 | `POST` | `/api/study-plan-drafts/{draftId}/versions/{versionId}/activate` | `200` |
| 제안 버전 취소 | `DELETE` | `/api/study-plan-drafts/{draftId}/versions/{versionId}` | `204` |
| 이전 버전 복구 | `POST` | `/api/study-plan-drafts/{draftId}/versions/{versionId}/restore` | `201` |
| 운영 규칙·OT 생성 | `POST` | `/api/study-plan-drafts/{draftId}/versions/{versionId}/operation-guide-generations` | `202` |

직접 수정과 순서 변경은 현재 계획 전체를 보내고 새 버전을 만든다. 기존 버전은 수정하지 않는다.

```json
{
  "parentVersionId": "2d64805b-4326-4b52-8765-474701d99fe1",
  "changeType": "MANUAL_EDIT",
  "plan": {
    "finalGoal": "SQLD 기출 100문제 풀이 완료",
    "weeks": []
  }
}
```

자연어 수정은 비동기로 처리한다.

```json
{"instruction":"3주차의 문제 수를 줄이고 JOIN 복습을 추가해줘."}
```

성공한 수정 요청은 `PROPOSED` 버전을 만든다. 사용자가 전후 비교 후 적용하면 해당 버전을 `ACTIVE`로, 기존 활성 버전을 `HISTORICAL`로 바꾼다. 취소는 `PROPOSED` 버전에만 허용하며 행을 삭제하지 않고 `DISCARDED`로 바꾼다. 복구는 과거 버전을 다시 활성화하지 않고 그 내용을 복사한 새 버전을 만든다.

운영 규칙·OT 생성도 같은 생성 작업 테이블을 사용하며 `type=OPERATION_GUIDE`로 구분한다. 결과는 기존 버전을 수정하지 않고 운영 안내가 채워진 새 `PROPOSED` 버전을 만든다.

## 4. 오류 코드

| 코드 | HTTP | 상황 |
| --- | ---: | --- |
| `STUDY_PLAN_DRAFT_NOT_FOUND` | 404 | 초안이 없거나 소유자가 아님 |
| `DRAFT_REVISION_CONFLICT` | 409 | 기대 revision과 현재 revision이 다름 |
| `DRAFT_NOT_CONFIRMED` | 409 | 확인하지 않은 초안으로 생성 요청 |
| `CURRICULUM_GENERATION_NOT_FOUND` | 404 | 생성 요청이 없거나 해당 초안 소속이 아님 |
| `CURRICULUM_VERSION_NOT_FOUND` | 404 | 버전이 없거나 해당 초안 소속이 아님 |
| `CURRICULUM_VERSION_CONFLICT` | 409 | 현재 활성 버전이 바뀌었거나 적용할 수 없는 상태 |
| `INVALID_CURRICULUM` | 400 | 직접 수정 결과가 구조 검증을 통과하지 못함 |

AI 내부 오류는 생성 조회의 `data.status=FAILED`로 반환한다. 내부 프롬프트, 모델 원문, 스택 트레이스는 응답에 노출하지 않는다.

## 5. ERD

```mermaid
erDiagram
    LEADER ||--o{ STUDY_PLAN_DRAFT : owns
    STUDY_PLAN_DRAFT ||--o{ CURRICULUM_GENERATION : requests
    STUDY_PLAN_DRAFT ||--o{ CURRICULUM_VERSION : has
    CURRICULUM_GENERATION o|--o| CURRICULUM_VERSION : produces
    CURRICULUM_VERSION o|--o{ CURRICULUM_GENERATION : source_for
    CURRICULUM_VERSION o|--o{ CURRICULUM_VERSION : parent_of

    LEADER {
        bigint id PK
    }

    STUDY_PLAN_DRAFT {
        uuid id PK
        bigint leader_id FK
        smallint current_step
        int revision
        string status
        jsonb input_json
        jsonb confirmed_profile_json
        timestamp created_at
        timestamp updated_at
    }

    CURRICULUM_GENERATION {
        uuid id PK
        uuid draft_id FK
        uuid source_version_id FK
        string type
        int draft_revision
        string status
        jsonb input_snapshot_json
        string model_name
        string prompt_version
        int retry_count
        int input_tokens
        int output_tokens
        string failure_code
        text failure_detail
        timestamp created_at
        timestamp started_at
        timestamp finished_at
    }

    CURRICULUM_VERSION {
        uuid id PK
        uuid draft_id FK
        uuid generation_id FK_UK
        uuid parent_version_id FK
        int version_number
        string status
        string change_type
        text change_request
        jsonb plan_json
        jsonb operation_guide_json
        jsonb validation_json
        timestamp created_at
    }
```

## 6. 테이블 규칙

### `study_plan_draft`

- `leader_id`는 `leader.id`를 참조한다.
- `(leader_id, status, updated_at DESC)` 인덱스로 이어하기 목록을 조회한다.
- `current_step`은 1~4, `revision`은 0 이상이다.
- `input_json`은 JSON object만 허용한다.
- `confirmed_profile_json`은 `PROFILE_CONFIRMED`에서만 필수다.

### `curriculum_generation`

- `type`: `INITIAL`, `AI_REVISION`, `OPERATION_GUIDE`.
- `source_version_id`는 수정·운영 안내 생성에서만 사용한다.
- 접수 당시 입력을 `input_snapshot_json`에 저장한다.
- `failure_detail`은 운영 로그·진단용이며 API에 그대로 노출하지 않는다.
- `(draft_id, created_at DESC)` 인덱스를 둔다.

### `curriculum_version`

- `(draft_id, version_number)`는 unique다.
- 하나의 초안에는 `ACTIVE` 버전이 최대 하나만 존재하도록 PostgreSQL partial unique index를 둔다.
- 새 버전 적용 시 기존 `ACTIVE`를 `HISTORICAL`로 바꾸고 새 버전을 `ACTIVE`로 바꾸는 작업을 한 트랜잭션에서 처리한다.
- `generation_id`는 AI가 만든 버전에서만 사용하며 unique다.
- `change_type`: `GENERATED`, `MANUAL_EDIT`, `REORDER`, `AI_REVISION`, `RESTORE`, `OPERATION_GUIDE`.
- 직접 수정·AI 수정·복구 모두 새 행을 만들며 기존 행을 변경하지 않는다.

```sql
CREATE UNIQUE INDEX uk_curriculum_version_active
    ON curriculum_version (draft_id)
    WHERE status = 'ACTIVE';
```

## 7. 구현 순서

1. `PUT`, `GET /api/study-plan-drafts/{draftId}`와 optimistic locking
2. 확인 API와 `confirmed_profile_json`
3. 생성 요청·조회 API를 고정된 결과로 연결
4. 구조 검증기와 `curriculum_version` 저장
5. 실제 AI 어댑터 연결
6. 직접 수정·순서 변경·버전 목록·복구
7. 자연어 수정과 운영 규칙·OT 생성

## 8. 후속 결정

- PDF 업로드가 확정되면 파일은 객체 스토리지에 저장하고 `study_plan_material` 메타데이터 테이블을 추가한다. 링크·목차 입력만 지원하는 동안에는 `input_json.references`로 충분하다.
- 생성 작업 실행 방식은 첫 구현에서 Spring 비동기 실행으로 시작할 수 있다. 서버 다중 인스턴스·재시작 복구가 필요해질 때 작업 큐를 검토한다.
- 주당 가용 시간 입력 여부와 85% 시간 상한은 화면 명세 확정 후 검증 규칙에 추가한다.
- 확정 커리큘럼으로 실제 운영 과제를 만드는 시점과 변환 규칙은 과제 공개 도메인과 별도로 합의한다.
