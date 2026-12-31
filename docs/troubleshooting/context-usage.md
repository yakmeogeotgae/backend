# 티켓 하나의 대화가 컨텍스트를 27만 토큰까지 씀

- 날짜: 2026-12-04
- 관련: #98

## 증상
티켓 #89의 대화는 요청 81번 동안 컨텍스트가 4.9만 토큰에서 26.7만 토큰까지 늘었다. 요청마다 그때의 컨텍스트 전체가 입력으로 들어가서, 누적 입력은 1,532만 토큰이었다.

기준값(고치기 전, 2026-12-04의 세션 기록, Sonnet 5.5). 단위는 토큰이다.

| 세션 | 요청 | 시작 | 최대 | 누적 입력 | 자동 압축 |
|---|---|---|---|---|---|
| 빈 세션 | 1 | 44,652 | 44,652 | 44,652 | 0 |
| #89 티켓 | 81 | 49,153 | 267,073 | 15,318,837 | 0 |
| #86 티켓 | 61 | 48,748 | 233,525 | 9,663,545 | 0 |
| 주제가 이어진 대화 | 174 | 44,160 | 366,804 | 31,281,481 | 2 |

- 요청은 API 요청의 수다.
- 시작과 최대는 요청 하나의 컨텍스트 크기다.
- 누적 입력은 요청마다의 컨텍스트를 더한 값이다.

#89의 단계별 컨텍스트는 `work` 시작 6.0만, spec 작성 14.5만, 승인 ① 16.2만, 끝 26.7만이었다.

## 재현
Claude Code는 세션 기록을 `~/.claude/projects/<대화를 연 폴더의 경로>/<세션 ID>.jsonl`에 남긴다. 폴더 이름은 경로에서 영문과 숫자가 아닌 글자를 `-`로 바꾼 것이다. 아래 코드를 파일로 저장하고 세션 기록의 경로를 인자로 주면 위 표의 값이 나온다.

```python
"""세션 기록마다 요청 수, 시작과 최대 컨텍스트, 누적 입력, 자동 압축 횟수, 모델을 센다."""
import json
import sys
from pathlib import Path

for path in sys.argv[1:]:
    sizes, models, compactions = {}, set(), 0
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        row = json.loads(line)
        compactions += bool(row.get("isCompactSummary"))
        message = row.get("message") or {}
        usage = message.get("usage")
        # 서브에이전트의 요청(isSidechain)은 메인 대화의 컨텍스트가 아니라 세지 않는다.
        if row.get("type") != "assistant" or row.get("isSidechain") or not usage:
            continue
        models.add(message.get("model"))
        # 응답 하나가 여러 줄에 나뉘어 적히므로 요청 ID로 한 번만 센다.
        sizes[row.get("requestId") or message.get("id")] = (
            usage.get("input_tokens", 0)
            + usage.get("cache_read_input_tokens", 0)
            + usage.get("cache_creation_input_tokens", 0))
    if sizes:
        values = list(sizes.values())
        print(f"{Path(path).stem[:8]} 요청 {len(values)} 시작 {values[0]} 최대 {max(values)} "
              f"누적 {sum(values)} 압축 {compactions} 모델 {sorted(models)}")
```

```bash
python3 context_usage.py ~/.claude/projects/<폴더>/*.jsonl
```

요청 하나의 컨텍스트는 `input_tokens`, `cache_read_input_tokens`, `cache_creation_input_tokens`의 합이다. 캐시에서 읽은 토큰도 컨텍스트를 차지한다.

## 원인
티켓 #98을 만들 때 #89의 세션 기록에서 찾은 원인이다.

1. 티켓 하나를 spec부터 PR까지 한 대화에서 진행했다. spec을 쓰려고 읽은 8.5만 토큰을 승인 ① 뒤의 요청 53번이 계속 실었다.
2. 같은 규칙이 두 번 들어왔다(3.1만 토큰). AI가 규칙 파일(`.claude/rules/`)을 Bash로 읽으면, 그 뒤에 Claude Code가 경로에 맞는 규칙을 자동으로 넣을 때 같은 내용이 한 번 더 들어온다. Read 도구로 읽은 규칙 파일은 겹치지 않았다.
3. AI가 여러 파일을 Bash 한 명령으로 통째로 출력했다. 이 읽기에는 규칙의 자동 로드가 걸리지 않는다. 출력이 커서 Claude Code가 파일(`tool-results/`)로 저장하면, AI가 그 파일을 통째로 다시 읽었다.
4. 스킬이 문서를 절이 아닌 전체로 읽게 했다(예: `docs/guide/documents.md`).

## 고친 방법
- `work` 스킬이 승인 ①의 문서를 커밋한 뒤 멈추고 `/clear`를 알린다. 새 대화가 "이어서 해"로 TDD 개발부터 한다. 훅(`.claude/hooks/guard.py`)은 승인 ①을 받은 대화의 `src/` 수정을 거절한다. 훅은 spec을 `초안`으로 본 대화의 세션 ID를 워크트리의 Git 폴더에 적어 대화를 구분한다. `/clear`는 세션 ID를 바꾼다.
- 훅이 Bash의 `cat`, `bat`, `nl`, `less`, `more`로 규칙 파일을 출력하는 명령을 거절한다.
- 훅이 저장된 출력(`tool-results/`)을 범위 없이 Read하는 호출을 거절한다.
- `CLAUDE.md`에 읽기 규칙을 더했고, 스킬(`work`, `journal`, `prepare`)의 규칙 읽기 지시를 Read 도구로 바꿨다.

원인 4는 고치지 않았다. 절만 읽게 하면 줄어드는 것이 2천 토큰 안팎(추정)이고, 승인 ① 뒤의 `/clear`가 그 문서를 개발의 요청에서 뺀다.

고친 뒤의 값은 아직 재지 않았다. 같은 모델로 티켓 몇 개를 진행한 뒤 재서 이 문서에 보탠다.

## 배운 점
- `CLAUDE.md`의 "읽기"와 `docs/guide/flow.md`의 "티켓마다"로 옮겼다.
- 훅의 명령은 대화를 연 폴더의 `guard.py`를 실행한다. 메인 폴더에서 연 대화는 병합 뒤 메인 폴더를 최신으로 만들어야 새 훅을 쓴다.
