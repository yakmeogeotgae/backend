# Spec: 카카오 가입

- 상태: 승인
- 관련: ADR-0006, ADR-0008, `docs/domain/member.md` R-MEMBER-1~3, `docs/domain/auth.md` R-AUTH-1, `features/member-login.md`, `policy/member.md` MEM-1 로그인 수단, MEM-2 계정과 회원, MEM-3 가입 완료, MEM-6 닉네임 정하기, MEM-7 닉네임 길이, MEM-8 닉네임 문자, MEM-9 닉네임 중복, MEM-11 프로필 이미지, MEM-12 이메일, MEM-13 가입 조건

## 목표
카카오 계정으로 가입을 마치면 회원과 소셜 계정이 생기고, 서버 토큰을 받는다.

## 범위
- 할 것:
  - 카카오 토큰 확인: 카카오의 토큰 정보 조회로 카카오 회원 ID와 앱 ID를 받는다 (티켓 담당자의 결정)
  - 가입 API: 가입 동의, 닉네임, 프로필 아이콘
  - 회원, 소셜 계정, 기기 로그인의 필드와 마이그레이션
  - 서버 토큰 발급: jjwt와 HS256. 액세스 토큰 1시간, 리프레시 토큰 14일 (ADR-0006, 서명 방식은 티켓 담당자의 결정)
  - 설정: 환경 변수 `JWT_SECRET`(서명 비밀 값)과 `KAKAO_APP_ID`
- 안 할 것:
  - 기존 회원의 로그인 (#21)
  - 요청의 액세스 토큰 검사와 Spring Security (#16)
  - 토큰 재발급과 로그아웃, 기기 로그인의 해지 (#17)
  - Apple 가입 (#19), 닉네임과 아이콘 변경 (#18), 탈퇴 (#20)
  - 가입 동의의 저장
  - 카카오의 이메일과 프로필 사진 (MEM-11, MEM-12)
- 먼저 필요: 없음

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를 따른다. "거절"의 오류 코드는 표에 적은 코드다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 카카오 토큰이 확인되고, 그 카카오 계정으로 가입한 회원이 없고, 요청의 값이 모두 규칙에 맞는다 | 회원, 소셜 계정, 기기 로그인이 하나씩 생긴다. 응답에 액세스 토큰, 리프레시 토큰, 회원(`id`, `nickname`, `profileIcon`)이 있다 |
| AC-2 | 닉네임의 앞뒤에 공백이 있거나 글자 사이에 공백이 연속한다 | 앞뒤 공백을 지우고 연속한 공백을 한 칸으로 줄인 값을 저장하고 응답한다. 예: `  콩이   누나  `는 `콩이 누나`다 |
| AC-3 | 닉네임의 길이가 AC-2의 처리 뒤 0자(공백만 입력)나 31자 이상이다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `error.data`에 `field`가 `nickname`인 항목과 사유가 있다. 1자와 30자는 받는다. 글자 수는 유니코드 코드 포인트로 센다 |
| AC-4 | 닉네임에 완성된 한글(가~힣), 영문 대소문자, 숫자, 글자 사이의 띄어쓰기가 아닌 문자가 있다. 한글 낱자, 초성·중성·종성으로 나눠 입력된 한글, 기호, 이모지, 한자, 일본어, 보이지 않는 문자다 | AC-3과 같이 거절한다. 조건마다 거절한다 |
| AC-5 | 다른 회원이 같은 닉네임을 쓰고 있다 | 가입한다 |
| AC-6 | 이용약관 동의, 개인정보 수집 동의, 만 14세 이상 확인 중 하나라도 `true`가 아니다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `field`는 `true`가 아닌 항목의 이름이다. 항목마다 거절한다 |
| AC-7 | `profileIcon`이 준비된 아이콘의 코드가 아니다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `field`는 `profileIcon`이다 |
| AC-8 | `provider`가 `KAKAO`가 아니다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `field`는 `provider`다 |
| AC-9 | 요청에 필수 값이 없다 (`provider`, `providerToken`, `nickname`, `profileIcon`, 동의 세 항목) | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `field`는 없는 값의 이름이다 |
| AC-10 | AC-3, AC-4, AC-6~AC-9로 거절한다 | 카카오를 호출하지 않는다. 회원, 소셜 계정, 기기 로그인이 생기지 않는다 |
| AC-11 | 카카오가 토큰이 유효하지 않다고 답한다 (HTTP 401) | 401 `DEFAULT_UNAUTHENTICATED`로 거절한다. 아무것도 생기지 않는다 |
| AC-12 | 카카오가 알려 준 앱 ID가 이 앱의 ID(`KAKAO_APP_ID`)와 다르다 | 401 `DEFAULT_UNAUTHENTICATED`로 거절한다. 아무것도 생기지 않는다 |
| AC-13 | 카카오가 3초 안에 답하지 않는다 / 연결하지 못한다 / AC-11이 아닌 오류로 답한다 | 503 `AUTH_PROVIDER_UNAVAILABLE`로 거절한다. 아무것도 생기지 않는다. 3초는 AI의 제안이다 |
| AC-14 | 그 카카오 계정으로 가입한 회원이 이미 있다 | 409 `MEMBER_ALREADY_SIGNED_UP`으로 거절한다. 기존 회원과 소셜 계정은 바뀌지 않고, 기기 로그인이 새로 생기지 않는다 |
| AC-15 | 같은 카카오 계정의 가입 요청이 동시에 온다 | 정확히 하나만 성공한다. 나머지는 AC-14와 같이 거절한다. 회원, 소셜 계정, 기기 로그인은 하나씩만 남는다 |
| AC-16 | 가입이 성공한다 | 액세스 토큰은 서버의 서명이다. 회원 ID와 기기 로그인 ID를 담고, 발급한 지 1시간이 지나면 만료된다. 만료 직전과 만료 직후를 구분한다 |
| AC-17 | 가입이 성공한다 | 리프레시 토큰은 서버의 서명이다. 회원 ID를 담고, 발급한 지 14일이 지나면 만료된다. 만료 직전과 만료 직후를 구분한다. 액세스 토큰과 서로 대신 쓰지 못하는 종류다 |
| AC-18 | 가입이 성공한다 | 기기 로그인에는 리프레시 토큰의 해시만 저장한다. 리프레시 토큰의 원문은 DB 어디에도 없다 |
| AC-19 | 가입의 성공과 모든 거절 | 카카오 토큰은 DB에 저장하지 않는다. 카카오 토큰과 서버 토큰의 원문이 로그에 없다 |
| AC-20 | `JWT_SECRET`이 없거나 32바이트보다 짧다 | 앱이 시작하지 못한다. HS256의 최소 키 길이는 RFC 7518이다 |
| AC-21 | DB에 소셜 계정을 저장한다 | 같은 회원의 소셜 계정은 하나만 저장된다. 같은 제공자와 제공자 회원 ID의 소셜 계정도 하나만 저장된다 (R-AUTH-1) |
| AC-22 | 카카오 토큰에 공백, 제어 문자, ASCII가 아닌 문자가 있다. 조건마다 거절한다. 공백뿐이거나 빈 토큰은 이 기준이 아니라 AC-9다 | 카카오를 호출하지 않고 401 `DEFAULT_UNAUTHENTICATED`로 거절한다. 아무것도 생기지 않는다. 토큰의 원문이 로그에 없다 |

카카오 토큰의 형식은 공개된 규칙이 아니라서, 보이는 ASCII 문자(공백을 뺀 `!`~`~`)만 있는 토큰을 카카오에 묻는다(AI의 제안). HTTP 헤더에 쓸 수 없는 값은 예외 메시지로 토큰 원문이 새기 때문이다.

## API

### 가입
`POST /v1/members`. 액세스 토큰이 필요 없다.

요청:

```json
{
  "provider": "KAKAO",
  "providerToken": "카카오 액세스 토큰",
  "nickname": "콩이 누나",
  "profileIcon": "ICON_1",
  "termsAgreed": true,
  "privacyAgreed": true,
  "ageConfirmed": true
}
```

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "accessToken": "...",
    "refreshToken": "...",
    "member": {
      "id": "1",
      "nickname": "콩이 누나",
      "profileIcon": "ICON_1"
    }
  },
  "error": null
}
```

### 프로필 아이콘
기획이 아이콘의 종류를 정하지 않았다. 아래 값은 임시이고, 코드 목록(enum)으로 둔다 (티켓 담당자의 결정).

| 코드 |
|---|
| `ICON_1` |
| `ICON_2` |
| `ICON_3` |

### 오류 코드
표의 코드, 상태, 로그 수준, 메시지는 AI의 제안이다. 메시지의 문구는 기획이 정하지 않았다.

| 코드 | 상태 | 로그 수준 | 메시지 |
|---|---|---|---|
| `AUTH_PROVIDER_UNAVAILABLE` | 503 | WARN | 소셜 로그인을 잠시 사용할 수 없습니다. 잠시 후 다시 시도해 주세요. |
| `MEMBER_ALREADY_SIGNED_UP` | 409 | INFO | 이미 가입한 회원입니다. |

### 서버 토큰
액세스 토큰과 리프레시 토큰은 JWT다. 요청의 액세스 토큰 검사(#16)와 재발급(#17)이 아래 내용을 쓴다 (AI의 제안).

| 토큰 | 담는 것 |
|---|---|
| 액세스 토큰 | 회원 ID, 기기 로그인 ID, 종류(`access`), 발급과 만료 시각 |
| 리프레시 토큰 | 회원 ID, 종류(`refresh`), 토큰마다 다른 고유 값, 발급과 만료 시각 |

## 데이터 변경
마이그레이션 `V2`로 V1의 테이블에 컬럼과 제약을 더한다. 컬럼의 길이는 AI의 제안이다.

| 테이블 | 컬럼과 제약 |
|---|---|
| `member` | `nickname` VARCHAR(30) NOT NULL, `profile_icon` VARCHAR(30) NOT NULL |
| `social_account` | `member_id` BIGINT NOT NULL (`member` 참조, UNIQUE), `provider` VARCHAR(20) NOT NULL, `provider_member_id` VARCHAR(50) NOT NULL, (`provider`, `provider_member_id`) UNIQUE |
| `device_login` | `member_id` BIGINT NOT NULL (`member` 참조), `refresh_token_hash` VARCHAR(64) NOT NULL (UNIQUE) |

`refresh_token_hash`는 SHA-256의 16진수 문자열이다. 기기 로그인의 해지 상태는 #17이 더한다. 탈퇴한 회원의 소셜 계정을 지우는 방법은 #20이 정한다(R-AUTH-3).

## 정해야 할 것
- 프로필 아이콘의 실제 목록: 기획이 정하면 코드 목록과 마이그레이션을 바꾼다 (`features/member-login.md` "정하지 않은 것")
- 가입 동의를 저장할지, 약관의 버전과 동의 시각을 남길지: 법적 요건을 출시 전에 확인한다 (`policy/member.md` MEM-13)
- 만 14세 확인의 법적 요건: 출시 전에 확인한다 (`policy/member.md` MEM-13)
- 카카오 앱 ID의 값: 카카오 개발자 콘솔의 설정이다. 담당자가 정한다
- 운영의 `JWT_SECRET` 보관과 교체: 정하지 않았다 (`docs/architecture.md` "배포")
- 가입 요청의 횟수 제한: 정하지 않았다
