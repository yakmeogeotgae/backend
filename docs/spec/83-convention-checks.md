# Spec: 컨벤션과 테스트 규칙의 검사 다섯 개 추가

- 상태: 승인
- 관련: `.claude/rules/conventions.md`의 "서비스와 구현 계층", "코드 모양", "현재 시각", `.claude/rules/testing.md`의 "테스트를 끄지 않는다", "시간과 무작위", "DB" (기획 없음)

## 목표
리뷰어만 보던 규칙 가운데 코드로 판정할 수 있는 다섯 가지를 검사로 막는다. 서버의 API와 동작은 그대로다.

## 범위
- 할 것:
  - 검사 다섯 개를 더한다: 테스트의 비활성화·`sleep`·`@Transactional`, 도메인 객체의 현재 시각, 테스트 코드 밖의 `var`, 구현 계층 메서드 이름의 인프라 용어, 빌더와 Fixture의 체이닝 줄바꿈
  - 지금의 코드에서 줄바꿈 검사에 걸리는 줄을 고친다
  - `.claude/rules/conventions.md`의 "코드 모양"에 "줄바꿈 규칙"의 문장을 더한다
  - 리뷰어의 "구조 검사가 잡지 못하는 영역"과 테스트 규칙의 구조 검사 설명을 맞춘다
- 안 할 것:
  - 커밋할 때나 AI가 턴을 끝낼 때 검사를 돌리는 것. 위반은 `./gradlew build`와 CI에서 드러난다
  - Gradle 설정의 테스트 제외를 검사하는 것. 리뷰가 본다
  - `sleep`이 아닌 방법의 시간 기다림(예: `LockSupport.parkNanos`, 반복해서 시각을 읽는 대기)
  - 도메인 객체가 직접 읽지 않는 현재 시각(예: 프레임워크의 애너테이션이나 DB가 채우는 값, 다른 객체를 거쳐 읽는 값)
  - 구현 계층이 도메인 객체에 현재 시각을 넘기는지, 한 트랜잭션이 시각 하나를 쓰는지의 검사. 리뷰가 본다
  - `ForUpdate`, `WithLock`, `FetchJoin`이 아닌 인프라 용어
  - 이름이 `builder`, `newBuilder`가 아닌 메서드로 시작하는 빌더의 체이닝(예: 테스트의 `accessTokenBuilder("7").signWith(key)`, `mvcTester.post().uri(path)`). 한 줄에 써도 통과한다
  - Fixture를 변수에 담은 뒤 이어 쓰는 체이닝. 한 줄에 써도 통과한다
  - `*`로 static import한 Fixture의 호출로 시작하는 체이닝의 검사. 예: `import static ...MemberFixture.*;` 뒤의 `member().nickname("콩이").create();`는 한 줄에 써도 통과한다. 리뷰가 본다
  - 줄바꿈을 자동으로 고치는 것
- 먼저 필요: 없음. #85가 먼저 병합되면 그 코드에도 검사를 통과시킨다

## 줄바꿈 규칙
`.claude/rules/conventions.md`의 "코드 모양"에 아래를 더한다.

> - 빌더나 Fixture의 체이닝에 값을 넣는 호출이 있으면, 작업하는 사람은 호출마다 줄을 **반드시** 나눠야 한다.
>
> 빌더의 체이닝은 `builder`나 `newBuilder`라는 이름의 호출로 시작하고, Fixture의 체이닝은 이름이 `Fixture`로 끝나는 클래스의 호출로 시작한다. 라이브러리의 빌더도 같다. 값을 넣는 호출은 시작하는 호출 뒤의, 인자를 받는 호출이다. 시작하는 호출(예: `MemberFixture.member()`)은 나누는 대상이 아니다. 값을 넣는 호출이 없는 체이닝(예: `MemberFixture.member().create()`)은 위 요구의 대상이 아니다.

## 수용 기준
"실패한다"는 위반 예시 코드에 건 검사의 결과다. 조건이 여럿이면 조건마다 실패한다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 테스트 코드가 `@Disabled`, 실행 조건 애너테이션(`@DisabledIf…`, `@EnabledIf…`, `@DisabledOn…`, `@EnabledOn…` 등), `Assumptions` 중 하나를 쓴다 | 검사가 실패한다 |
| AC-2 | 테스트 코드가 `Thread`나 `TimeUnit`의 `sleep`을 부른다 | 검사가 실패한다 |
| AC-3 | 테스트 클래스에 `@Transactional`이 있거나, 테스트 메서드에 있거나, `@Transactional`을 품은 애너테이션(예: `@DataJpaTest`)이 있다 | 검사가 실패한다 |
| AC-4 | 도메인 계층의 클래스나 `BaseEntity`가 `java.time`의 `now`, `System.currentTimeMillis`, `new Date()`로 현재 시각을 읽는다 | 검사가 실패한다 |
| AC-5 | 테스트 코드 밖에서 `var`를 쓴다 (지역 변수, `for`, `try`, 람다의 매개변수) | 검사가 실패한다 |
| AC-6 | 구현 계층의 메서드 이름에 `ForUpdate`, `WithLock`, `FetchJoin`이 있다 (이름의 처음에 오는 `forUpdate`, `withLock`, `fetchJoin` 포함) | 검사가 실패한다 |
| AC-7 | 구현 계층이 이름에 위의 말이 든 인프라 계층의 메서드를 부른다 | 검사를 통과한다 |
| AC-8 | 값을 넣는 호출이 있는 빌더나 Fixture의 체이닝에서 호출 둘이 한 줄에 있다. 라이브러리의 빌더 포함 | 검사가 실패한다 |
| AC-9 | 값을 넣는 호출이 있는 체이닝을 호출마다 줄을 나눠 쓰거나, 값을 넣는 호출이 없는 체이닝을 한 줄에 쓴다 | 검사를 통과한다 |
| AC-10 | 테스트 코드에서 `var`를 쓴다 | `var` 검사를 통과한다 |
| AC-11 | 지금의 코드 | 다섯 검사를 통과하고 `./gradlew build`가 통과한다 |
| AC-12 | [문서] `.claude/rules/conventions.md`의 "코드 모양"을 읽는다 | "줄바꿈 규칙"의 문장과 설명이 있다 |
| AC-13 | [문서] `.claude/agents/code-reviewer.md`의 "구조 검사가 잡지 못하는 영역"과 `.claude/rules/testing.md`의 "추가 테스트 종류"를 읽는다 | 다섯 검사가 잡는 것은 구조 검사의 설명에 있고, 리뷰어의 목록에는 검사가 잡지 못하는 것만 있다 |
