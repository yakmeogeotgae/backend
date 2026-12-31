# Spec: 값의 목록 매핑을 ID를 가진 엔티티로 통일

- 상태: 승인
- 관련: `docs/domain/family.md` R-FAMILY-11, ADR-0008, ADR-0012, ADR-0020, `docs/spec/63-invite-attempt-limit.md`

## 목표
애그리거트 안의 값의 목록을 매핑하는 방식을 하나로 맞춘다. 남은 `@ElementCollection`인 초대 코드 입력 제한의 틀린 입력을 엔티티로 바꾼다.

## 범위
- 할 것: 틀린 입력을 엔티티로 변경, 마이그레이션, 컨벤션의 요구 추가, 구조 검사 추가
- 안 할 것:
  - 클라이언트가 보는 동작의 변경
  - 삭제 상태로 남은 틀린 입력의 정리. 행은 계속 쌓인다
  - 같은 회원의 코드 입력 여러 개가 동시에 오는 경우의 처리. 한꺼번에 보내면 5번보다 많이 시도하는 경우가 있고, 틀린 입력의 일부를 세지 않는 경우가 있다. 첫 틀린 입력 둘이 겹치면 한 요청이 500으로 실패한다
- 먼저 필요: #123 (병합됨)

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 10분 이상 지난 틀린 입력이 있는 회원이 다시 틀리게 입력한다 | 지난 틀린 입력은 삭제 상태로 남고, 새 틀린 입력이 더해진다 |
| AC-2 | 초대 코드를 확인하거나 참여하며 입력 제한을 겪는다 | 거절, 풀리는 시각, 세는 방법이 `docs/spec/63-invite-attempt-limit.md`의 수용 기준과 같다 |
| AC-3 | 전체 검사를 돌린다 | 구조 검사가 도메인 계층에 `@ElementCollection`이 없음을 확인한다 |
| AC-4 | [문서] `.claude/rules/conventions.md`의 "엔티티"를 읽는다 | "작업하는 사람은 애그리거트 안의 값의 목록을 루트의 ID를 가진 엔티티로 **반드시** 둬야 한다(ADR-0020)." 요구가 있다 |
| AC-5 | [문서] `.claude/rules/testing.md`의 "추가 테스트 종류"를 읽는다 | 구조 검사가 확인하는 것에 도메인 계층의 `@ElementCollection`이 있다 |

## 데이터 변경
마이그레이션 `V202612132016__add_invite_attempt_failure_base_columns.sql`.

`invite_attempt_failure`에 더하는 컬럼.

| 컬럼 | 타입 | 제약 |
|---|---|---|
| `id` | `BIGINT` | 자동 증가. 기본 키 |
| `created_at` | `TIMESTAMP(6)` | 필수 |
| `updated_at` | `TIMESTAMP(6)` | 필수 |
| `status` | `VARCHAR(255)` | 필수. `ACTIVE`, `DELETED` |
| `deleted_at` | `TIMESTAMP(6)` | 선택 |

이미 있는 행은 `status`가 `ACTIVE`이고, `created_at`과 `updated_at`이 `failed_at`과 같다. 기존 컬럼, 외래 키, 인덱스는 그대로다.
