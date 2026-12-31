# Plan: 리뷰 뒤에 줄이 준 파일의 근거를 리뷰 때의 파일로 검사

- 상태: 승인
- spec: `docs/spec/101-review-evidence-line-shrink.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `check_review.py`: `tests`의 파일 위치가 지금 파일의 줄 밖이면 `.review/reviewed-head`의 커밋에 있던 그 파일(`git show <커밋>:<경로>`)의 줄 수로 다시 본다. `addedAfterReview`의 파일 위치는 지금 파일로만 본다. 맨 위 설명의 "줄이 파일 안인지만 본다"를 맞춘다 | AC-1, AC-2, AC-3, AC-4: 임시 저장소에 리뷰할 때의 커밋, 그 뒤에 줄인 파일, 리뷰어 응답, 데이터를 만들고 검사를 실행해 확인 |
| 2 | `code-review-data.md`의 문서 티켓 규칙에서 검사가 보는 것을 고치고, 줄이 줄어도 `tests`의 값을 바꾸지 않는다는 문장을 더한다 | AC-5 (읽어서) |

검사와 도구의 테스트는 두지 않는다(`.claude/rules/testing.md`의 "두지 않는 테스트"). 작업 1의 확인은 실행한 명령과 결과를 승인 ②의 보고에 적는다.
