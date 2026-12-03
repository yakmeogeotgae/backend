# Spec: 기기 로그인을 리프레시 토큰으로 이름 변경

- 상태: 승인
- 관련: `docs/domain/auth.md`(리프레시 토큰), ADR-0009, `docs/architecture.md`

## 목표
리프레시 토큰의 해시를 가진 애그리거트가 이름에서 그것을 보이게 한다. 동작과 저장하는 값은 바꾸지 않는다.

## 범위
- 할 것:
  - domain 문서(auth, notification)의 용어와 애그리거트 이름을 `리프레시 토큰`(`RefreshToken`)으로 바꾼다.
  - 행위 `시작`(`start`)을 `발급`(`issue`)으로 바꾼다. `로그아웃`(`logout`)과 `해지`(`revoke`)는 그대로 둔다.
  - 코드의 클래스, 저장소, 매니저, 메서드, 테스트 이름을 바꾼다.
  - 액세스 토큰의 클레임 `did`를 `rid`로 바꾼다.
  - 테이블 `device_login`과 이름 붙은 제약을 바꾼다.
  - ADR-0009와 `docs/architecture.md`의 용어를 맞춘다.
- 안 할 것:
  - 기획의 "기기별 로그인"(`policy/member.md` MEM-4)은 그대로 쓴다.
  - `SignUp*`과 `Auth*`의 구조 합치기는 #42에서 한다.
  - 대체된 ADR-0006의 본문은 고치지 않는다.
  - ADR-0005의 동사 경로 문구는 이 티켓에서 다루지 않는다.
  - 로그아웃과 해지의 동작, 재발급 때 해지 여부를 보는 방식은 바꾸지 않는다.
  - 병합한 spec(#15, #16, #21)은 고치지 않는다.
- 먼저 필요: #21 병합 (완료)

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가입(`POST /v1/members`)이 성공하면 | 기존과 같이 토큰 둘을 응답하고, 리프레시 토큰의 해시를 가진 행 하나를 저장한다 |
| AC-2 | 로그인이 성공하면 | 기존과 같이 토큰 둘을 응답하고, 리프레시 토큰의 해시를 가진 행 하나를 저장한다 |
| AC-3 | 액세스 토큰을 발급하면 | 토큰은 `rid` 클레임에 리프레시 토큰의 ID를 담고, `did` 클레임은 담지 않는다 |
| AC-4 | 이름을 바꾸기 전에 발급한 액세스 토큰(`did` 클레임)을 만료 전에 쓰면 | 기존과 같이 서명과 만료로 확인해 통과한다 |
| AC-5 | 마이그레이션을 적용하면 | 기존 `device_login`의 행이 `refresh_token`에 같은 ID, 회원 ID, 해시로 남는다 |
| AC-6 | 마이그레이션을 적용하면 | 회원 ID의 외래 키와 해시의 유일 제약이 새 이름으로 남고, 같은 규칙으로 작동한다 |

## API
변경 없음.

## 데이터 변경
- 마이그레이션 `V3__rename_device_login_to_refresh_token.sql`을 더한다. 번호는 `next` 스킬의 점검(2026-12-03 기준)으로 구했다.
- 테이블 `device_login`을 `refresh_token`으로 바꾼다. 행과 값은 바꾸지 않는다.
- 제약 `fk_device_login_member`를 `fk_refresh_token_member`로, `uk_device_login_refresh_token_hash`를 `uk_refresh_token_hash`로 바꾼다.
- PostgreSQL이 V1에서 붙인 이름 `device_login_pkey`, `device_login_status_check`, `device_login_id_seq`를 `refresh_token_`으로 시작하는 이름으로 바꾼다.
