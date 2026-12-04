# 문서 작성

`docs/guide/documents.md`의 정책과 양식, `.claude/rules/doc-style.md`의 문체를 따른다. 초안을 쓰기 전에 두 파일을 읽는다.

1. spec을 쓰기 전에, 티켓의 작업이 지금 필요한지 따진다. 의문이 있으면 그것부터 묻는다.
2. 답이 없으면 spec을 쓸 수 없는 질문을 모아 한 번에 묻는다. 세부 케이스는 `docs/guide/documents.md`의 "spec"을 따른다.
3. 초안을 한 번에 쓴다: domain(바뀔 때) → ADR(필요할 때) → spec → plan
   - spec의 `API`를 쓰기 전에 `.claude/rules/api-design.md`를 **반드시** 읽는다. 기억이나 앞 대화에 기대면 어긋난 spec이 승인에 올라간다.
   - plan의 구조 스케치를 쓰기 전에 `docs/architecture.md`의 "계층의 책임"과 "트랜잭션", `.claude/rules/conventions.md`의 "서비스와 구현 계층"을 **반드시** 읽는다.
   - 마이그레이션이 필요하면 버전을 `TZ=Asia/Seoul date +%Y%m%d%H%M`으로 구해 `데이터 변경`에 적는다(`.claude/rules/conventions.md`의 "마이그레이션").
4. 스스로 확인한다.
   - spec의 `API`를 `.claude/rules/api-design.md`에 한 줄씩 대어 봤나
   - 바꾼 규칙과 결정을 적은 다른 곳을 검색해 맞췄나
   - 기획이나 답에 없는 요구를 넣지 않았나
   - 묻지 않은 세부 케이스를 spec의 `안 할 것`에 적었나
   - 모든 수용 기준이 plan의 "검증할 내용"에 있나
   - 정해야 할 것이 남았나. **남았으면 승인을 요청하지 않고 묻는다.** 정하지 않은 것을 승인받으면 구현하며 AI가 대신 정하게 된다.
5. 보고를 `.review/approval-1.md`에 쓰고 `report` 스킬로 연다. spec, plan, 바뀐 domain·ADR·아키텍처를 함께 연다. 이미 있던 문서를 고쳤으면 `git diff -- <그 문서> > .review/docs.diff`도 함께 연다.
   ```markdown
   ## 이번에 만들 것
   (사용자가 보는 동작으로 두세 줄)

   ## AI가 정한 것

   ## domain에서 바뀐 것
   (없으면 "없음")
   ```
6. **승인 ①**을 받는다. 승인 전에는 코드를 쓰지 않는다. 요구가 바뀌면 짠 코드를 버리게 된다.
   - 기각: 고쳐서 다시 요청한다.
   - 승인: 상태를 `승인`으로 바꾸고 문서를 로컬 커밋한다. 개발 중에 문서가 바뀌면 diff로 드러난다.
