# Plan: 초대 코드 보기의 응답을 객체 하나로 변경

- 상태: 승인
- spec: `docs/spec/89-invite-code-single.md`

보기 응답의 목록을 확인하던 #60의 테스트는 객체와 `null`을 확인하게 바꾸고, `@Covers`는 이 spec의 수용 기준으로 바꾼다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 보기가 초대 코드 하나를 돌려주기 (family의 응용 계층) | AC-1(그 가족의 쓸 수 있는 코드 하나), AC-2(초대 코드를 만든 적이 없는 가족, 만료된 코드만 있는 가족: 각각 없다). 60:AC-6과 60:AC-7의 거절은 그대로다 |
| 2 | 초대 코드 API의 경로와 보기의 응답, API 문서의 설명 (family의 표현 계층) | AC-1(경로, 객체의 모양, `expiresAt`의 형식), AC-2(`data`가 `null`), AC-3(새 경로, 201, 값의 전달, 응답의 모양) |
| 3 | E2E | 가족을 만들고 코드를 보면 `data`가 `null`이다. 코드를 만들면 보기가 그 코드다. 다시 만들면 보기가 새 코드다 (AC-1, AC-2, AC-3) |

## 구조
- `POST /v1/families/{familyId}/invite-code`: `FamilyController.issueInviteCode` → `FamilyService.issueInviteCode` → `FamilyReader.findForLeader` → `InviteCodeManager.issue`. 경로만 바뀐다.
- `GET /v1/families/{familyId}/invite-code`: `FamilyController.findInviteCode` → `FamilyService.findInviteCode` → `FamilyReader.findForLeader` → `InviteCodeReader.findUsable`.
- `FamilyService.findInviteCode`는 `Optional<InviteCode>`를 돌려준다. 컨트롤러는 값이 있으면 `InviteCodeResponse`로 바꾸고, 없으면 `data`를 `null`로 내린다.
- 새 클래스, DTO의 변경, 트랜잭션의 변경이 없다.
