# Plan: 테스트 파일이 없는 티켓이 보고 화면 검사를 통과하게 함

- 상태: 승인
- spec: `docs/spec/33-doc-ticket-review-check.md`

검사 스크립트는 파이썬이다. 확인은 `.claude/skills/report/scripts/test_check_review.py`의 unittest이고 `python3 -m unittest`로 손으로 돌린다. 테스트를 먼저 쓴다. 임시 폴더에 가짜 저장소(spec, 리뷰어 응답, `diff.patch`, 파일)를 만들어 `check()`를 부른다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 테스트를 쓴다: 문서 티켓의 위치 근거 통과, 없는 파일·범위 밖 줄·시작이 끝보다 큰 줄의 실패, 없는 이름의 실패, 테스트 파일이 있는 티켓의 이전 판정, `diff.patch`가 없을 때 | AC-1~7 |
| 2 | `check_review.py`에 문서 티켓 판정(`diff.patch`의 바뀐 파일과 테스트 파일 규칙)과 파일 위치 검사를 더한다. 맨 위 설명도 고친다 | AC-1~7 |
| 3 | `code-review-data.md`의 `acceptance` 규칙에 문서 티켓의 근거를 더한다 | AC-8 |
| 4 | `code-reviewer.md`의 `확인함` 조건에 문서 티켓의 근거를 더한다 | AC-8 |
| 5 | 이 티켓의 보고로 실제 검사를 돌려 통과하는지 본다 | AC-1 |
