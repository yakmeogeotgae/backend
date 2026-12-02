# 코드 리뷰 화면의 데이터

`.review/review-data.js`에 `window.REVIEW = { ... };` 한 문장으로 쓴다. 안은 JSON 문법이다.
글 속의 백틱은 코드 모양으로 보인다. HTML은 쓰지 않는다.

```js
window.REVIEW = {
  "title": "#번호 제목",
  "verdict": "사람이 지금 할 일을 한 문장으로",
  "summary": ["사용자가 보는 동작으로 두세 줄"],

  "decisions": [{
    "question": "무엇을 정해야 하는가",
    "situation": "그대로 두면 무슨 일이 생기는가",
    "options": [{ "key": "A", "recommended": true, "text": "방법과 그 결과" }],
    "finding": "f1"
  }],

  "reviewerCounts": { "block": 1, "advice": 0 },
  "findings": [{
    "id": "f1",
    "severity": "차단", "handling": "정해 주세요",
    "title": "무슨 일이 생기는지 한 문장",
    "problem": "어떤 입력이나 상황에서 무엇이 잘못되는가",
    "basis": "문서의 문장이나 시나리오",
    "reason": "어떻게 고쳤는지, 왜 반영하지 않는지, 왜 묻는지",
    "code": { "file": "저장소 최상위부터의 경로", "start": 40, "lines": ["원본 줄"], "mark": [42], "note": "표시한 줄 아래에 보일 한 문장" },
    "change": { "label": "제안 또는 고친 내용", "file": "경로", "lines": [" 그대로인 줄", "-지운 줄", "+더한 줄"] }
  }],

  "notSeen": [], "unverified": [], "objections": [],
  "spec": "docs/spec/번호-요약.md",
  "reviewFiles": [".review/review.md"],
  "acceptance": [{
    "id": "AC-1", "behavior": "상황 → 결과",
    "tests": ["리뷰어가 적은 테스트 이름"], "verdict": "확인함",
    "reason": "확인 못 함일 때의 이유", "addedAfterReview": ["리뷰 뒤에 추가한 테스트 이름"]
  }],
  "decidedByAI": [], "specChange": "없음",
  "checks": [{ "command": "실행한 명령", "result": "결과" }],
  "commits": [{ "title": "커밋 제목", "files": "파일" }],
  "onApprove": "승인하면 위 커밋으로 정리해 push하고 PR을 만듭니다."
};
```

## 규칙
- 화면 위의 `응답 원문` 탭은 같은 폴더의 `review.html`을 보여 준다.
- **핵심만 쓴다.** 한 항목은 한두 문장이다. 맨 위의 요약만 읽어도 지금 할 일을 알 수 있어야 한다.
- `findings`는 **리뷰어가 보고한 순서 그대로** 둔다. 화면의 번호(#1, #2 …)는 이 순서이고 응답 원문의 번호와 같다.
- **리뷰어의 모든 지적을 `findings`에 넣는다.** `reviewerCounts`는 리뷰어가 보고한 수다. 수가 다르면 화면에 경고가 뜬다.
- 정해 주세요, 차단, 권고, 확인한 수용 기준의 수는 요약에 자동으로 표시된다.
- `severity`는 `차단`, `권고` 중 하나이고 화면의 색이 된다. `handling`은 `정해 주세요`, `반영함`, `반영 안 함` 중 하나다.
- `정해 주세요`인 지적은 `decisions`에도 넣는다. 화면은 둘을 합쳐 한 번만 보여 주므로 같은 설명을 두 번 쓰지 않는다.
- `acceptance`는 두 곳에서 가져온다. 직접 판정하지 않는다. 리뷰어가 보지 못한 기준은 아래 규칙을 따른다.
  - `id`, `behavior`: **spec**의 수용 기준. 상황과 결과를 짧게 줄인다. 번호는 모두 적는다.
  - `tests`, `verdict`, `reason`: **리뷰어 응답의 `수용 기준` 표** 그대로. `verdict`는 `확인함`, `확인 못 함` 중 하나다. 바꾸지 않는다.
- **문서 티켓**(`.review/diff.patch`가 바꾼 파일에 테스트 파일이 없는 티켓. 테스트 파일은 경로에 `test`나 `spec`이 있는 파일이다. 폴더 이름이 `.git`, `.claude`, `.review`, `.explain`, `docs`, `node_modules`, `build`, `dist`, `target`, `out` 중 하나인 곳 아래의 파일은 뺀다. 그래서 `.claude/` 아래의 테스트 코드만 바뀐 티켓도 문서 티켓이다)은 `tests`에 테스트 이름 대신 기준의 결과가 적힌 곳의 `저장소 최상위부터의 경로:줄` 또는 `경로:시작-끝`을 적는다. 리뷰어 응답의 표와 같은 값이다. 검사는 파일이 저장소 안에 있는지, 줄이 파일 안인지만 본다. 테스트 파일을 바꾼 티켓은 모든 기준에 테스트 이름이 필요하다.
- 리뷰 뒤에 테스트를 추가했으면 `verdict`는 그대로 두고 `addedAfterReview`에 적는다. 화면에 "리뷰 후 추가, 리뷰어 미확인"으로 보인다. 필요 없으면 생략한다.
- 마지막 리뷰 뒤에 **추가했거나 바꾼 수용 기준**은 리뷰어가 보지 못한 것이다. `verdict`는 `확인 못 함`, `tests`는 `[]`, `reason`은 "리뷰 후 추가한 기준. 리뷰어 미확인"(바꿨으면 "바꾼 기준"), 새 테스트는 `addedAfterReview`에 적는다. 검사는 `.review/spec-reviewed.md`와 비교해 이 기준을 가려낸다. 리뷰할 때 있던 기준을 리뷰어가 빠뜨리면 검사는 실패한다.
- 화면은 `반영함`인 지적이나 `addedAfterReview`가 있으면 "추가분 리뷰해" 선택지를 보인다. 판단이 실제와 다를 때만 `changedAfterReview`를 적는다. 그 밖의 이유로 마지막 리뷰 뒤에 코드나 수용 기준이 바뀌었으면 `true`, 추가 리뷰 뒤에 바뀐 것이 없으면 `false`다.
- `reviewFiles`는 리뷰어 응답 파일의 목록이다. 추가 리뷰를 했으면 뒤에 더한다. 같은 번호는 뒤의 응답을 따른다. 이때 `findings`는 앞 리뷰의 지적 뒤에 추가 리뷰의 지적을 잇고, `reviewerCounts`는 합친 수다.
- spec이 없는 티켓은 `spec`을 `null`, `acceptance`를 빈 배열로 둔다.
- `notSeen`은 리뷰어의 "본 것"에서 확인 못 함인 것이다.
- **코드는 파일을 읽어 그대로 옮긴다.** 기억으로 쓰지 않는다. `start`는 첫 줄의 실제 줄 번호다. 문제를 이해하는 데 필요한 줄만 넣는다(보통 15줄 이하).
- `code`의 줄은 반영하기 전이든 후든 **지금 파일의 내용**이다. 이미 반영했으면 `change`에 diff의 해당 부분을 옮기고 `code`는 생략할 수 있다.
- 아직 적용하지 않은 코드는 `change.label`을 "제안"으로 한다.
- 내용이 없는 목록은 빈 배열로 둔다. 항목을 지우지 않는다.
