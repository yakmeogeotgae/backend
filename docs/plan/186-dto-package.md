# Plan: DTO를 도메인의 dto 패키지로 모음

- 상태: 승인
- spec: `docs/spec/186-dto-package.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 입력 DTO 22개를 `dto/command`와 `dto/query`로 옮긴다. `ArchitectureTest`의 `input` 규칙 둘을 "구조"의 `dto` 규칙으로 바꾼다 | AC-4, AC-5, AC-6. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 2 | 결과 DTO 8개를 `dto/result`로 옮긴다. `callAnotherApplicationClass`에서 `application/dto`의 예외를 지운다 | AC-6. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 3 | `DoseDetail`을 `DoseWithRecord`로, `PrescriptionDetail`을 `PrescriptionWithMedicine`으로 바꾼다 | AC-6. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 4 | 요청 DTO 20개와 응답 DTO 16개를 `dto/request`와 `dto/response`로 옮긴다. `ArchitectureTest`에 `request`와 `response`의 규칙을 더한다 | AC-2, AC-3, AC-6 |
| 5 | `SocialIdentity`와 `AppleIdentity`를 `auth/dto/result`로 옮기고 정적 팩토리 메서드로 만든다. 구조 검사가 외부 연동 계층의 `result` 참조를 허용하고 구현 계층의 record 참조를 막게 한다 | AC-4, AC-6, AC-8. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 6 | 응답 DTO 4개를 없애고 결과 DTO를 그대로 응답한다. `@Schema`를 결과 DTO로 옮긴다 | AC-6, AC-9. 지금의 컨트롤러 테스트와 E2E 테스트가 JSON 기대값의 변경 없이 통과한다 |
| 7 | 구조 검사의 규칙마다 어기는 클래스를 잠깐 두어 실패를 실행으로 확인하고 지운다 | AC-2~AC-5, AC-8. 규칙은 검사 자체라 테스트를 따로 두지 않는다. 묶은 계층마다 확인한다 |
| 8 | `./gradlew build`를 실행한다 | AC-1. AC-7은 승인 ①의 문서 변경으로 확인한다 |

작업 1과 2 사이에는 `dto`와 `implement`가 서로 참조하지 않는다. 결과 DTO를 옮긴 뒤에 응답 DTO를 옮겨야 패키지 사이에 순환이 생기지 않는다.

## 구조
서비스의 호출 순서, 구현 계층 클래스, 입력 DTO의 묶음, 트랜잭션의 위치는 그대로다. 컨트롤러는 로그인, 재발급, 복용 달력, 먹임, 건너뛰기에서 서비스가 돌려준 결과 DTO를 바꾸지 않고 응답한다. `DoseResponse`는 `DoseRecordSummary`를 그대로 담는다.

구조 검사의 규칙:
- 표현 계층과 `request`, `response`가 아닌 클래스는 `request`와 `response`를 참조하지 않는다
- 도메인, 인프라 계층은 `dto` 패키지를 참조하지 않는다
- 외부 연동 계층은 `request`, `response`, `command`, `query`를 참조하지 않는다
- 외부 연동 계층은 구현 계층의 인터페이스가 아닌 클래스를 참조하지 않는다
- `dto` 패키지는 표현, 응용, 구현, 인프라, 외부 연동 계층과 `shared`를 참조하지 않는다
