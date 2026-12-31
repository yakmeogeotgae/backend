# 프로젝트 설정

- 이 파일에는 값만 적는다. 흐름과 규칙의 위치는 `docs/guide/`다.
- 빈 값이 필요해지면 AI는 사람에게 묻고, 답을 받은 값을 이 파일에 채운다.

## 기획
- 위키: `../wiki` (https://github.com/yakmeogeotgae/wiki)
- 피그마: 없음 (값은 파일 주소. 읽는 도구는 정하지 않았다)
- 슬랙: 없음 (값은 기획을 논의하는 채널. 읽는 도구는 정하지 않았다)
- 읽는 법: 로컬 파일. `status: 확정`인 문서만 근거로 쓴다. 정책서(`policy/`)와 기능 명세(`features/`)가 다르면 정책서를 따른다.
- 참조 방식: 정책은 번호와 이름으로 가리킨다 (예: DOSE-5 놓침의 기준). 번호가 없는 문서는 파일 경로로 가리킨다. 번호의 앞 글자는 위키의 파일을 뜻한다: DOSE `policy/dose.md`, FAM `policy/family.md`, MEM `policy/member.md`, NOTI `policy/notification.md`, PET `policy/pet.md`, RX `policy/prescription.md`

## 티켓
- 도구: GitHub Issues (`yakmeogeotgae/backend`). 에픽은 `epic` 라벨의 상위 이슈, 티켓은 그 하위 이슈다(모음 티켓은 에픽에 넣지 않는다). 마일스톤은 에픽에 쓰지 않는다.
- 조회·등록 방법: `gh issue list`, `gh issue view`. 에픽은 `gh issue create --label epic`, 티켓은 `gh issue create --parent {에픽 번호} --label ticket`. 양식은 `.github/ISSUE_TEMPLATE/task.md`다.
- 제목: `종류: 요약` (요약은 명사형). API 티켓(엔드포인트를 새로 만드는 티켓)의 요약은 `대상 동작`이고 동작 둘을 묶지 않는다 (예: `feat: 반려동물 등록`)
- PR과 연결하는 방법: PR 본문의 `Closes #{티켓 번호}`
- 완료 처리 방법: 티켓은 PR이 병합되면 자동. 에픽은 하위 티켓이 모두 끝난 뒤 닫는다.
- 라벨: `epic`, `ticket`
- 모음 티켓: 제목이 `chore: 하네스 개선 모음`인 열린 티켓 (둘 이상이면 번호가 가장 큰 것). 새로 만들 때는 `gh issue create --title "chore: 하네스 개선 모음" --label ticket`

## 명령
- 빌드: `./gradlew bootJar`
- 테스트: `./gradlew test`
- 전체 검사: `./gradlew build` (컴파일, 테스트와 구조 검사, 포맷 검사, jar)
- 포맷: `./gradlew spotlessApply`

## Git
- 기본 브랜치: develop
- 운영 브랜치: main
- 브랜치 이름: `종류/번호-요약` (예: `feat/12-kakao-login`)
- 커밋·PR 제목: `종류: 요약 (#번호)` (예: `feat: 카카오 로그인 추가 (#12)`. 요약은 명사형). `develop`에서 `main`으로 보내는 PR은 `chore: v버전 운영 배포` (예: `chore: v1.0.0 운영 배포`)
- 버전: `v1.0.0`부터 시작한다. 버그 수정만 있거나 이미지만 새로 만들었으면 끝 자리, 새 기능이 있으면 가운데 자리, 이미 설치된 앱이 못 쓰게 되는 API 변경이 있으면 앞 자리를 올린다. 앱의 버전과 따로 간다
- 종류: feat, fix, chore, docs, refactor, test, style, perf, ci, build, revert
- 병합 방식: Squash. `develop`에서 `main`으로는 Merge commit
- 병합 전 리뷰: 본인 외 1명 (혼자 하면 본인)
- 리뷰어 지정: 없음 (혼자 작업)
- PR 라벨: 제목의 종류와 같은 라벨 하나 (예: `feat`)
- PR 담당자: PR을 만든 계정
- PR을 Draft로 만들기: 아니오

## 협업
- 승인 ①②: 티켓 담당자
- 일지 파일: `docs/journal/YYYY-MM-DD.md` (팀은 팀의 이름 규칙. 예: `YYYY-MM-DD-작성자.md`)
- 프론트와 병렬 개발: 아니오
- API 계약: (병렬일 때) 파일 위치, 범위 (기본: 에픽마다)
