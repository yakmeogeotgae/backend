---
paths:
  - "src/**/*.java"
  - "src/main/resources/db/migration/*.sql"
---

# 컨벤션

코드 작성 방법이다. 의존 방향, 계층의 책임, 트랜잭션은 `docs/architecture.md`에, API의 약속은 `.claude/rules/api-design.md`에, 테스트는 `.claude/rules/testing.md`에 있다. 언어와 프레임워크에 따른 것은 "Java와 Spring"에, 이 프로젝트에만 맞는 값은 "이 프로젝트"에만 적는다.

새 클래스는 이 저장소의 같은 계층 클래스와 모양을 맞춘다. 문서와 그 클래스가 다른 경우에는 문서를 따른다.

## 공통
### 설계
- 다른 객체의 상태를 꺼내 밖에서 판단하지 않는다. 그 객체가 스스로 확인하고 거절하거나 질의 메서드로 답한다.
- 실패한 호출은 객체의 상태를 호출 전과 같게 둔다. 예: 검사를 모두 끝낸 다음에 상태를 바꾼다.
- 겪지 않은 문제를 풀려고 인터페이스, 계층, 클래스를 만들지 않는다. 같은 일을 하는 구현이 둘 이상이거나, 테스트에 대역이 필요하거나, 외부 시스템을 부르는 경우에는 만든다.
- API 요청과 지금의 코드로 만들 수 없는 상황을 막는 코드는 쓰지 않는다. 예: 조회에서 이미 거르는 삭제된 주문을 `cancel`에서 다시 거절하지 않는다. 악의적인 요청과 겹친 요청은 만들 수 있는 상황이다. 값과 `null`의 검사는 이 규칙의 대상이 아니다.

### 이름
- 도메인의 말은 `docs/domain/`의 영어 이름을 쓴다. 새 용어는 코드에 쓰기 전에 그 문서에 적는다.
- 행위의 이름은 업무에서 일어나는 일을 말한다. 예: `setStatus`가 아니라 `cancel`. 업무의 말이 없는 단순한 갱신인 경우에는 `update`처럼 단순하게 짓는다.
- 메서드 이름에 `For`를 쓰지 않는다. 무엇으로 찾거나 확인하는지는 `By`로, 목적은 `To`로 적는다. 예: `findForCancel`이 아니라 `findToCancel`
- 삭제되지 않은 것만 찾는 조건은 이름에 적지 않는다. 조회의 기본이다.
- 새 클래스와 새 공개 메서드의 이름은 plan의 구조 스케치에 적어 승인 ①에서 확인받는다. 개발하며 더하거나 바꾼 이름은 승인 ②의 "AI가 정한 것"에 적는다.

| 하는 일 | 이름 | 예 |
|---|---|---|
| 조회 | `find`, `exists`, `count`로 시작한다. 붙일 조건이나 목적이 없으면 그 말만 쓴다 | `findOrders`, `find` |
| 조건으로 찾기 | `By` + 조건 | `findByOwner(ownerId)` |
| 상위 자원 아래의 하나 찾기 | `findIn` + 상위 자원. 상태로 거르는 경우에는 상태의 말을 쓴다 | `findInShop(shopId, productId)`, `findActive(shopId, productId)` |
| 목적에 맞는 것만 찾기 | `findTo` + 동사 | `findToRemind(now)` |
| 잠그고 읽기 | `findToChange`. 잠그는 이유는 주석에 적는다 | `findToChange(orderId)` |
| 돌려주는 값이 없는 검증 | `validate` + 대상. `reject`와 `check`는 쓰지 않는다 | `validateOwner(orderId, memberId)` |
| 확인한 결과를 돌려주는 검증 | `verify` | `verify(token)` |

### 검증
| 무엇 | 어디서 |
|---|---|
| API가 아닌 곳에서 만들어도 안 되는 값 (길이, 문자, 공백 정리) | 도메인 객체. 요청 DTO에서는 검사하지 않는다 |
| 한 API에만 필요한 제한 (필수 여부, 입력 형식) | 요청 DTO |

- 클라이언트가 알아야 하는 실패와 개발자가 고칠 버그는 다른 예외로 던진다.

### 주석과 로그
- 이름, 타입, 메서드 본문을 읽으면 알 수 있는 내용은 주석에 적지 않는다. 이유와 예외는 적는다.
- 정책 번호, 도메인 규칙 ID, ADR 번호는 주석에 적지 않는다.
- 로그에 비밀 값, 토큰, 쿠키 원문, 개인정보를 절대 남기지 않는다. nginx의 접속 로그인 경우에는 요청한 쪽의 IP를 남긴다(담당자 결정). 운영자의 접속 기록인 경우에는 운영 DB에서 실행한 명령과 맥미니에 접속한 IP를 남긴다(ADR-0029).
- 로그의 형식은 `[클래스명] 명사형 설명 - key=value`다. 대상의 식별자를 남긴다. 예: `[OrderManager] 주문 - orderId=1, productId=2`

### 코드 모양
- 부르는 메서드의 이름이 값의 뜻을 말해 주면 상수로 빼지 않고 그 자리에 적는다. 예: `setCorePoolSize(10)`
- 지역 변수로 받은 값을 다음 줄에서 그대로 돌려주지 않는다. 호출을 바로 `return`한다.

## Java와 Spring
### 클래스의 이름
| 종류 | 이름 | 예 |
|---|---|---|
| 컨트롤러, 서비스 | `Controller`, `Service`. `UseCase`와 `Command`는 붙이지 않는다 | `OrderService` |
| 찾아서 돌려주는 구현 계층 | `Reader` | `OrderReader` |
| 상태를 바꾸는 구현 계층 | `Manager` | `OrderManager` |
| 검증만 하는 구현 계층 | 돌려주는 값이 없으면 `Validator`, 확인한 결과를 돌려주면 `Verifier` | `OrderValidator`, `TokenVerifier` |
| `Manager`에서 떼어 낸 클래스 | 맡은 역할의 말. 또 `Manager`를 붙이지 않는다. 다른 엔티티를 맡는 경우에는 그 엔티티의 `Manager`로 짓는다 | `OrderCleaner`, `OrderItemManager` |
| 요청 DTO | 도메인 + 동사 + `Request` | `OrderCreateRequest` |
| 응답 DTO | `Response` | `OrderResponse` |
| 입력 DTO | 행위 + 도메인의 개념. 생성은 `New`, 수정은 `Update`나 `Modify`, 그 밖은 업무의 동사 | `NewOrder`, `UpdateOrder`, `CancelOrder` |

### 서비스와 구현 계층
- 의존은 `@RequiredArgsConstructor`로 주입한다. 테스트 클래스도 같다. 주입받은 값을 바꿔 필드에 두는 경우에는 생성자를 직접 쓴다.
- 로그는 `@Slf4j`로 남긴다.
- 컨트롤러와 서비스는 유스케이스가 아니라 도메인마다, `Manager`와 `Reader`는 애그리거트마다 하나씩 둔다. 공개 메서드가 "이 프로젝트"의 수를 넘는 경우에는 역할로 나눈다.
- 컨트롤러와 서비스에서 같은 일을 하는 메서드는 이름이 같다. 구현 계층의 이름은 달라도 된다. 예: 서비스의 `findOrder`, 구현 계층의 `find`
- 서비스는 확인만 하고 결과를 쓰지 않을 때 `Reader`가 아니라 `Validator`를 부른다.

### DTO
입력 DTO는 표현 계층이 만들어 응용 계층과 구현 계층에 넘기는 값의 묶음이다. 위치와 참조 규칙은 `docs/architecture.md`의 "DTO"에 있다.

- 입력 DTO, 결과 DTO, 응답 DTO는 record로 쓰고 `@Builder(access = AccessLevel.PRIVATE)`를 붙인다. 정적 팩토리 메서드가 안에서 빌더를 쓴다. 중첩 record도 같다.
- 정적 팩토리 메서드의 이름은 값 하나를 받으면 `from`, 여럿을 받으면 `of`다.
- 입력 DTO는 요청 DTO의 변환 메서드가 만든다. 요청 DTO가 없는 조회인 경우에는 컨트롤러가 만든다. 요청의 모양이 아니라 도메인의 개념으로 묶고, 값이 하나여도 묶는다. 예: 가입 요청은 가입 동의, 소셜 계정, 회원 정보로 나눈다.
- 경로의 식별자가 입력 DTO의 대상을 가리키면 본문의 값과 함께 담는다. 대상이 속한 상위 자원의 식별자는 담지 않고 따로 넘긴다. 예: `productManager.update(shopId, updateProduct)`
- 서비스는 구현 계층에 넘길 값이 입력 DTO에 셋 이상이면 DTO를 그대로 넘기고, 하나나 둘이면 꺼내 넘긴다(담당자 결정). 다른 도메인도 부르는 메서드인 경우에는 수와 관계없이 꺼내 넘긴다. 예: `productManager.register(shopId, newProduct)`, `shopManager.rename(shopId, renameShop.name())`
- 결과 DTO의 필드가 응답과 같으면 응답 DTO를 만들지 않고 결과 DTO를 그대로 돌려준다. 엔티티를 담은 결과 DTO는 응답 DTO로 바꾼다.
- 표현 계층이 읽을 값은 응용 계층이 모두 읽어 둔다.
- 요청 DTO는 도메인 계층의 클래스를 참조하지 않는다. enum인 경우에는 필드로 받아도 된다.

### 엔티티
- 기본 생성자는 `protected`로 쓰고, 매개변수 있는 생성자는 두지 않는다. 정적 팩토리 메서드가 `new`로 만들고 필드를 채워 돌려준다.
- 정적 팩토리 메서드의 이름은 도메인 동사다. 없으면 `create`다. `of`와 `from`은 쓰지 않는다. 예: `Order.place`
- 애그리거트 루트는 직접 가진 값과 자기 불변식을 검사한다. 직접 가진 값과 받은 값 객체의 `null`은 값을 채우는 곳에서 `requireNonNull`로 막는다.
- 다른 애그리거트는 연관관계 없이 id로만 가리키고, 그 상태를 바꾸지 않는다.

### 값 객체
- `@Embeddable` record로 쓰고, 자기 값의 규칙은 compact 생성자에서 검사한다.
- 구현 계층이 만들어 애그리거트 루트의 정적 팩토리 메서드에 넘긴다. 루트의 상태로 계산하는 값 객체인 경우에는 루트가 만든다.

### 예외와 시각
- 요청 DTO의 검증 어노테이션에는 한국어 `message`를 단다.
- 사용자 입력의 검사에 `requireNonNull`과 `Assert.hasText`를 쓰지 않는다. 400이 아닌 500이 된다.
- 도메인 객체(`BaseEntity` 포함)는 현재 시각을 직접 읽지 않고 인자로 받는다. 응용 계층과 구현 계층은 직접 읽어도 된다. 한 트랜잭션에서 여러 객체가 같은 시각을 써야 하는 경우에는 응용 계층이 시각 하나를 넘긴다.

### API 문서
- Swagger 어노테이션은 컨트롤러가 아니라 추상 클래스 `XxxControllerDocs`에 둔다. 컨트롤러는 그 클래스를 상속하고 요청 매핑 메서드를 모두 덮어쓴다.
- `XxxControllerDocs`에는 `@Tag`를, 추상 메서드마다 `@Operation`을 단다. 오류 코드와 상태는 `@Operation`의 `description`에 적는다.
- 요청 DTO, 응답 DTO, 그대로 응답하는 결과 DTO의 필드마다 설명과 예시를 `@Schema`로 단다. 중첩 record도 같다.

### Java의 모양
- 테스트 코드 밖에서는 `var`를 쓰지 않는다.
- 빌더와 Fixture의 체이닝은 값을 넣는 호출마다 줄을 나눈다. 라이브러리의 빌더도 같다. 값을 넣는 호출이 없는 경우에는 나누지 않는다.
- 테스트 코드 밖에서는 서비스, `Reader`, `Manager`, 도메인 행위의 호출을 다른 메서드의 인자로 바로 넣지 않는다. 지역 변수로 받아 다음 줄에서 넘긴다. 정적 팩토리 메서드의 호출인 경우에는 바로 넣는다. 예: `orderRepository.save(Order.place(...))`

## 이 프로젝트
| 항목 | 값 |
|---|---|
| 공개 메서드의 수 | 컨트롤러, `XxxControllerDocs`, 서비스, 구현 계층의 클래스마다 7개(담당자 결정) |
| `For`의 예외 | 리포지토리의 `findForUpdate…` |
| 사용자 입력의 오류 | `CustomException.validation(field, reason)`. `field`는 요청 필드의 이름과 같다 |
| 그 밖에 클라이언트가 알아야 하는 실패 | `CustomException` |
| 개발자가 고칠 버그 | 표준 예외 |
| 시각 | `Asia/Seoul`의 `LocalDateTime`. 시간대는 전역 설정 한 곳에서 맞춘다 |
| 값의 목록 | 루트의 ID를 가진 엔티티로 둔다(ADR-0020) |

### 마이그레이션
- 파일의 이름은 `V{yyyyMMddHHmm}__설명.sql`이다. 일시는 버전을 정하는 때의 KST다(ADR-0013). 예: `V202612041520__add_family_code.sql`

아래는 `main`에 첫 버전이 병합된 뒤부터 지킨다. "운영의 버전"은 운영 서버에서 지금 도는 버전이다.
- 마이그레이션을 적용한 DB에서 운영의 버전도 뜨고 저장하게 쓴다(ADR-0033).
- 운영의 버전이 쓰는 테이블과 컬럼은 지우지 않는다. 그것을 쓰지 않는 버전이 운영 서버에서 뜬 뒤에 지운다.
- 운영의 버전이 쓰는 테이블과 컬럼의 이름은 바꾸지 않는다. 코드의 이름만 바꾸고 `@Table`이나 `@Column`의 `name`에 DB의 이름을 적는다.
- 운영의 버전이 쓰는 테이블에 더하는 컬럼은 비워 둘 수 있게 하거나 기본값을 둔다.
