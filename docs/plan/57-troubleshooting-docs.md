# Plan: 트러블슈팅 문서의 자리를 만들고 테스트 DB 연결 한도 문제를 기록

- 상태: 승인
- spec: `docs/spec/57-troubleshooting-docs.md`

작업 1만 테스트로 확인하고, 나머지는 문서라 읽어서 확인한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `DocumentRulesTest`의 "검사에서 빼는 문서" 시험에 `docs/troubleshooting/` 아래 경로를 더하고(red), `Documents`의 기록 목록에 그 폴더를 더한다(green) | AC-6 |
| 2 | `documents.md`의 "문서 종류" 표에 `docs/troubleshooting/`를 더하고, "트러블슈팅" 절에 양식과 배운 점의 규칙을 적는다 | AC-1, AC-2, AC-3 |
| 3 | `documents.md`의 정책(결론만, 작업 과정, 상태)에 일지와 트러블슈팅 문서의 예외를 적는다 | AC-4 |
| 4 | 맞출 곳의 제외 목록(`documents.md`, `code-reviewer.md`, `review-and-report.md`)에 트러블슈팅 문서를 더한다 | AC-5 |
| 5 | `docs/troubleshooting/test-db-connection-limit.md`를 PR #56과 `docs/journal/2026-12-03.md`의 #19 절을 근거로 쓴다 | AC-7 |
