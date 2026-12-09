# 회원 (member)

- 상태: 승인

## 용어
| 한국어 | 영어 | 뜻 |
|---|---|---|
| 회원 | `Member` | 가입을 마친 사용자 |
| 닉네임 | `Nickname` | 회원이 직접 정하는 이름 |
| 프로필 아이콘 | `ProfileIcon` | 회원의 프로필 이미지로 쓰는 준비된 아이콘 |
| 가입 동의 | `SignUpConsent` | 가입에 필요한 약관·개인정보 동의와 나이 확인 |
| 탈퇴 | `Withdrawal` | 회원이 서비스를 그만두는 일 |
| 탈퇴한 회원 | `WithdrawnMember` | 탈퇴한 사람이 남긴 기록에 보이는 이름 |

## 관계
- 탈퇴하지 않은 회원 하나는 닉네임 하나와 프로필 아이콘 하나를 가진다.
- 여러 회원의 닉네임은 같은 경우가 있다 (`policy/member.md` MEM-9 닉네임 중복).
- 다른 도메인은 회원을 식별자로 가리킨다.

## 애그리거트
### 회원 (`Member`, 루트: 회원)
#### 속성
- 닉네임 (`nickname`): 값 객체 `Nickname`. 길이와 문자의 규칙을 스스로 지킨다 (R-MEMBER-2)
- 프로필 아이콘 (`profileIcon`): `ICON_1`, `ICON_2`, `ICON_3` (R-MEMBER-3)

#### 행위
- 가입 (`signUp`): 닉네임, 프로필 아이콘, 가입 동의를 받아 회원이 된다 (R-MEMBER-1)
- 닉네임 변경: 새 닉네임을 받는다 (R-MEMBER-2, `policy/member.md` MEM-10 닉네임 변경)
- 프로필 아이콘 변경: 새 아이콘을 받는다 (R-MEMBER-3)
- 탈퇴 (`withdraw`): 닉네임과 프로필 아이콘을 남기지 않는다 (R-MEMBER-4, R-MEMBER-5)

#### 규칙
- R-MEMBER-1: 가입에 필요한 것을 모두 마치기 전에는 회원이 없다 (`policy/member.md` MEM-3 가입 완료, MEM-13 가입 조건)
- R-MEMBER-2: 닉네임은 길이와 문자의 규칙을 지킨다 (`policy/member.md` MEM-7 닉네임 길이, MEM-8 닉네임 문자)
- R-MEMBER-3: 프로필 이미지는 준비된 아이콘 중 하나다 (`policy/member.md` MEM-11 프로필 이미지)
- R-MEMBER-4: 탈퇴한 회원의 닉네임과 프로필 아이콘은 남지 않고, 그가 남긴 기록은 남는다 (`policy/member.md` MEM-14 회원 탈퇴, MEM-15 탈퇴한 회원의 기록)
- R-MEMBER-5: 탈퇴는 되돌리지 않고, 다시 가입한 사람은 새 회원이다 (`policy/member.md` MEM-14 회원 탈퇴, MEM-16 다시 가입)

### 가입 동의 (`SignUpConsent`, 값 객체)
회원은 가입 동의를 저장하지 않는다 (R-MEMBER-1).

#### 속성
- 이용약관 동의 (`termsAgreed`)
- 개인정보 수집 동의 (`privacyAgreed`)
- 만 14세 이상 확인 (`ageConfirmed`)
