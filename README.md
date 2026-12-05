# potg-be

### 브랜치 전략
| 브랜치 | 용도 |
| --- | --- |
| `main` | 시연, 배포용. 항상 동작하는 상태 유지, 직접 push 금지 |
| `develop` | 기본 브랜치. 기능 PR이 모이는 곳 |
| `feat/{도메인}-{설명}` | 기능 개발 (예: `feat/assignment-publish`) |
| `fix/{도메인}-{설명}` | 버그 수정 (예: `fix/submission-late-check`) |
| `chore/{설명}` | 설정, 의존성, 기타 작업 (예: `chore/swagger-setup`) |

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
