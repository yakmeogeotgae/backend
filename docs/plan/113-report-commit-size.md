# Plan: 코드 리뷰 보고의 커밋별 변경 크기 표시와 기능 커밋 단위 조정

- 상태: 승인
- spec: `docs/spec/113-report-commit-size.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `check_review.py`가 커밋 계획을 검사하고 변경 크기를 센다. 센 값은 `.review/review-stats.js`에 쓴다 | AC-1, AC-2, AC-3, AC-4, AC-5 (임시 저장소에서 스크립트를 실행해서) |
| 2 | `code-review.html`이 `review-stats.js`를 읽어 맨 위 요약에 총 변경 크기를, 커밋 계획의 표에 커밋마다 변경 크기와 "아직 없음"을 보인다 | AC-1, AC-4 (만든 화면을 열어서) |
| 3 | `code-review-data.md`의 `commits` 예와 규칙을 고친다. `review-and-report.md`의 커밋 계획 줄을 경로의 목록에 맞춘다 | AC-6 (읽어서) |
| 4 | `pr.md`의 "묶는 기준"에 기능 커밋의 단위를 적고, 걸친 파일의 문장을 고친다 | AC-7, AC-8, AC-9 (읽어서) |

## 구조
클래스를 새로 만들지 않는다.

- 스크립트의 단위 테스트는 만들지 않는다.
- 커밋 계획의 모양: `"commits": [{ "title": "커밋 제목", "files": ["저장소 최상위부터의 경로"] }]`
- 기본 브랜치는 `docs/project.md`의 `- 기본 브랜치: <이름>` 줄에서 읽는다.
- 변경 파일과 줄 수는 `git merge-base origin/<기본 브랜치> HEAD`의 커밋과 `HEAD`를 `git diff --numstat --no-renames -z`로 비교해 읽는다. `-z`는 한글 경로를 따옴표로 감싸지 않게 한다.
- `review-stats.js`는 `window.REVIEW_STATS = { "total": { "files", "added", "deleted" }, "commits": [{ "files", "added", "deleted", "missing": ["아직 없는 경로"] }] };` 한 문장이다. `commits`의 순서는 커밋 계획과 같다. AI는 이 파일을 쓰지 않는다.
- `code-review.html`은 `review-data.js` 다음에 `review-stats.js`를 읽는다. `REVIEW_STATS`가 없으면 화면에 경고를 보인다.
- 커밋 계획의 표: `#`, `커밋`, `크기`(예: `9파일 +283 −0`), `파일`(경로를 한 줄에 하나씩)
- `pr.md`의 "묶는 기준" 표에 더할 줄:

  | 기준 | 내용 |
  |---|---|
  | 기능 커밋 | 의존 순서대로 도메인 모델 커밋과 API 커밋으로 나눔. 도메인 변경이 작으면 기능 커밋 하나로 둠 |
  | 도메인 모델 커밋 | 엔티티, 값 객체, 마이그레이션과 그 테스트 |
  | API 커밋 | 나머지 기능 코드(implement, application, presentation 등)와 그 테스트 |
  | 더 나누지 않음 | 계층마다, 클래스마다, API마다 나누지 않음. 나눈 뒤에도 큰 커밋은 그대로 둠. 크기는 티켓을 나눌 때 줄임 |

- `pr.md`의 걸친 파일 문장: "한 파일이 두 커밋에 걸치면 먼저 오는 커밋에 통째로 넣는다. 그렇게 넣으면 먼저 오는 커밋의 빌드가 깨질 때만 두 커밋을 합친다."
- `pr.md`에 예 한 줄: #107을 이 기준으로 묶으면 문서, 도메인 모델(9파일), API(16파일), 일지다.
