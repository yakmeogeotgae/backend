# Plan: 닉네임과 프로필 아이콘 변경

- 상태: 승인
- spec: `docs/spec/18-profile-change.md`

닉네임과 아이콘의 규칙은 `NicknameTest`와 `ProfileIconTest`가 전수로 확인한다. 위 계층은 변경이 그 규칙을 거치는지만 확인한다(`docs/testing.md`의 "계층").

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 닉네임 형식 검사(`@NicknameFormat`과 검사기, 그 테스트)를 `member.presentation.validation`으로 옮긴다 | 기존 검사기 테스트와 가입 요청 테스트가 그대로 통과한다 |
| 2 | 닉네임 변경과 프로필 아이콘 변경 (member의 도메인 계층) | AC-2 (바꾼 값만 달라진다) |
| 3 | 내 정보 변경 (member의 구현·응용 계층) | AC-1~AC-3(DB에 남은 값), AC-4, AC-5(0자, 1자, 30자, 31자), AC-9(하나가 어긋나면 둘 다 그대로), AC-10(없는 회원, 삭제된 회원) |
| 4 | 내 정보 변경 API (member의 표현 계층): `MemberController`, `MemberControllerDocs`, `MemberUpdateRequest` | AC-1(경로, 값의 전달, 응답의 모양), AC-5(0자, 31자의 거절), AC-6(조건마다), AC-7, AC-8(필드마다, 없음과 `null`), AC-9(어긋난 필드의 이름) |
| 5 | E2E | 가입으로 받은 토큰으로 바꾼 값이 내 정보 조회에 보이고, 거절된 변경 뒤에는 앞의 값이 보인다 (AC-1, AC-9) |

## 구조
- `PATCH /v1/members/me`: `MemberController.updateMember` → `MemberService.updateMember` → `MemberManager.update`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받고, 서비스가 돌려준 회원 엔티티로 기존 `MemberResponse`를 만든다.
- `MemberService`는 `MemberReader`(조회)와 `MemberManager`(변경)에 의존한다. 서비스는 입력 DTO에서 값을 꺼내 넘긴다.
- `MemberManager.update`가 트랜잭션을 연다. `MemberReader.find`로 회원을 찾고, 두 값 객체를 모두 만든 다음에 `Member.changeNickname`, `Member.changeProfileIcon`을 부른다. 저장은 변경 감지가 한다.
- 입력 DTO는 `UpdateMemberProfile`(`member.application.dto`) 하나다. 닉네임과 아이콘을 담는다.
- 요청 DTO `MemberUpdateRequest`는 record이고 두 필드가 필수다.
- `auth`의 가입 요청 DTO는 옮긴 닉네임 형식 검사를 참조한다. 참조 방향은 지금처럼 `auth`에서 `member`다.
