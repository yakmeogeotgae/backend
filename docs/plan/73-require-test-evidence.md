# Plan: 제품 코드를 바꾼 티켓의 동작 기준에 테스트 근거 요구

- 상태: 승인
- spec: `docs/spec/73-require-test-evidence.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `test_check_review.py`에 제품 코드를 바꾼 티켓의 테스트를 먼저 쓰고(red) `check_review.py`의 문서 티켓 판정과 맨 위 설명을 고친다 | AC-1, AC-2, AC-3, AC-4 (unittest) |
| 2 | `code-review-data.md`의 문서 티켓 정의와 `code-reviewer.md`의 `확인함` 조건을 고친다 | AC-5 (읽어서) |
| 3 | 문서 정책의 "spec"에서 파일 위치 근거를 설명하는 문장을 고친다 | AC-6 (읽어서) |
