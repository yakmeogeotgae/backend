#!/usr/bin/env python3
"""승인과 흐름을 어기거나 컨텍스트를 낭비하는 Claude의 도구 호출을 거절하는 훅. `.claude/settings.json`이 부른다.

표준 입력의 훅 데이터(JSON)를 읽는다. 거절이면 표준 출력에 JSON을 쓰고, 통과이면 아무것도 쓰지 않는다.
훅이 실패하면 Claude Code는 도구 호출을 막지 않는다.
"""
import json
import os
import re
import shlex
import subprocess
import sys
from pathlib import Path

TICKET_BRANCH = re.compile(r"[a-z]+/(\d+)-.+")
FILE_TOOLS = ("Edit", "Write", "NotebookEdit")
# spec을 초안으로 본 대화의 세션 ID를 적는 파일이다. 워크트리의 Git 폴더에 둔다.
DRAFT_SESSION_FILE = "claude-draft-session"
# 파일을 통째로 출력하는 명령과, 그 명령으로 읽으면 자동 로드와 겹치는 규칙 파일의 폴더다.
WHOLE_FILE_COMMANDS = ("cat", "bat", "nl", "less", "more")
RULES_FOLDER = ".claude/rules/"
# Claude Code가 큰 도구 출력을 저장하는 폴더와, Read의 범위를 정하는 입력이다.
SAVED_OUTPUT_FOLDER = "tool-results"
READ_RANGE = ("offset", "limit", "pages")
COMMAND_SEPARATORS = ";&|()\n"
ENV_ASSIGNMENT = re.compile(r"\w+=")
# 명령 이름 앞에 오는 셸의 낱말이다. 예: `for f in a b; do cat $f; done`의 `do`
COMMAND_PREFIXES = ("do", "then", "else", "{", "!", "time", "command")
REVIEW_FILE = ".review/review.md"
REVIEWER = "code-reviewer"
# 리뷰어의 응답 형식(`.claude/agents/code-reviewer.md`)에서 빠지면 안 되는 제목과, 리뷰하지 못한 응답의 시작 말이다.
REVIEW_HEADINGS = ("## 본 것", "## 수용 기준", "## 지적")
NOT_REVIEWED = "리뷰하지 않음:"

# 명령에서 실행되지 않는 글자를 지운다. 커밋 메시지나 PR 본문에 적은 명령을 실행으로 보지 않기 위해서다.
LINE_CONTINUATION = re.compile(r"\\\n")
HEREDOC = re.compile(r"<<-?[ \t]*(['\"]?)(\w+)\1([^\n]*)\n.*?^[ \t]*\2[ \t]*$", re.MULTILINE | re.DOTALL)
QUOTED_OR_COMMENT = re.compile(r"'[^']*'|\"(?:\\.|[^\"\\])*\"|(?<![^\s;&|(])#[^\n]*", re.DOTALL)
# 명령이 시작하는 자리의 `gh pr create`(별칭 `new`)다.
PR_CREATE = re.compile(r"(?:^|[;&|(\n])[ \t]*(?:\w+=\S*[ \t]+)*gh[ \t]+pr[ \t]+(?:create|new)\b")


def git(folder, *args):
    """folder에서 git을 실행한 출력을 돌려준다. 실패하면 None이다."""
    result = subprocess.run(["git", "-C", str(folder), *args], capture_output=True, text=True)
    return result.stdout.strip() if result.returncode == 0 else None


def common_git_folder(folder):
    """저장소의 워크트리들이 함께 쓰는 .git 폴더. Git 저장소가 아니면 None이다."""
    return git(folder, "rev-parse", "--path-format=absolute", "--git-common-dir")


def in_project(folder):
    """folder가 이 대화의 저장소(워크트리 포함)에 있는지 확인한다."""
    mine = common_git_folder(os.environ.get("CLAUDE_PROJECT_DIR") or ".")
    other = common_git_folder(folder)
    return mine is not None and other is not None and os.path.samefile(mine, other)


def current_branch(folder):
    """브랜치가 없는 상태(detached HEAD)이면 빈 문자열이다."""
    return git(folder, "symbolic-ref", "--quiet", "--short", "HEAD") or ""


def base_branch(top):
    """`docs/project.md`에 적은 기본 브랜치. 적지 않았으면 None이다."""
    project = Path(top, "docs/project.md")
    if not project.is_file():
        return None
    found = re.search(r"^- 기본 브랜치: *(\S+)", project.read_text(encoding="utf-8"), re.MULTILINE)
    return found.group(1) if found else None


def target_branch(folder, top):
    """PR이 병합될 브랜치. 앞 티켓의 작업 브랜치를 기록했으면 그것이고, 아니면 기본 브랜치다."""
    branch = current_branch(folder)
    recorded = git(folder, "config", f"branch.{branch}.gh-merge-base") if branch else None
    return recorded or base_branch(top)


def draft_spec(top, branch):
    """티켓 브랜치의 번호를 가진 spec 중 상태가 초안인 파일. 없으면 None이다."""
    ticket = TICKET_BRANCH.fullmatch(branch)
    if not ticket:
        return None
    for spec in Path(top).glob(f"docs/spec/{ticket.group(1)}-*.md"):
        if "- 상태: 초안" in spec.read_text(encoding="utf-8").splitlines():
            return spec
    return None


def draft_session_file(folder):
    """워크트리마다 따로 있는 Git 폴더의 파일이라 커밋되지 않고, 워크트리를 지우면 함께 지워진다."""
    return Path(git(folder, "rev-parse", "--path-format=absolute", "--git-dir"), DRAFT_SESSION_FILE)


def remember_draft_session(data, folder):
    """folder의 티켓 spec이 초안이면 이 대화의 세션 ID를 적는다. 그 spec을 돌려준다."""
    spec = draft_spec(git(folder, "rev-parse", "--show-toplevel"), current_branch(folder))
    if spec and data.get("session_id"):
        draft_session_file(folder).write_text(data["session_id"], encoding="utf-8")
    return spec


def saw_draft(data, folder):
    """이 대화가 folder의 티켓 spec을 초안으로 본 대화인지 확인한다."""
    file = draft_session_file(folder)
    return file.is_file() and file.read_text(encoding="utf-8") == data.get("session_id")


def has_source_change(folder, top):
    """브랜치가 대상 브랜치에서 갈라진 뒤 src/에 변경이 있는지 확인한다. 커밋하지 않은 변경도 센다."""
    fork = git(folder, "merge-base", f"origin/{target_branch(folder, top)}", "HEAD")
    if fork is None:
        return True
    # `diff --quiet`는 차이가 있으면 실패로 끝난다.
    return (git(top, "diff", "--quiet", fork, "--", "src") is None
            or bool(git(top, "status", "--porcelain", "--", "src")))


def source_change_reason(data):
    """파일 수정을 거절하는 이유. 통과이면 None이다."""
    tool_input = data.get("tool_input") or {}
    target = tool_input.get("file_path") or tool_input.get("notebook_path")
    if not target:
        return None
    target = Path(os.path.abspath(os.path.join(data.get("cwd") or ".", target)))
    # 새 파일은 폴더가 아직 없는 경우가 있어, 있는 폴더까지 올라가 git에게 묻는다.
    folder = next(parent for parent in target.parents if parent.is_dir())
    top = git(folder, "rev-parse", "--show-toplevel") if in_project(folder) else None
    if top is None:
        return None
    spec = remember_draft_session(data, folder)
    # 절대 경로끼리 비교하지 않는다. 한글 폴더 이름은 같은 폴더도 글자의 조합 방식이 다른 경우가 있다.
    inside = Path(git(folder, "rev-parse", "--show-prefix") or ".") / target.relative_to(folder)
    if inside.parts[0] != "src":
        return None
    branch = current_branch(folder)
    if branch == base_branch(top):
        return (f"기본 브랜치({branch})에서는 src/를 고칠 수 없습니다. "
                "/next로 티켓의 워크트리를 만들고 거기서 고치세요.")
    if spec:
        return (f"승인 ① 전이라 src/를 고칠 수 없습니다. docs/spec/{spec.name}의 상태가 초안입니다. "
                "승인을 받고 상태를 승인으로 바꾼 뒤에 고치세요.")
    # 개발하다 돌아와 다시 받은 승인 ①은 src/의 변경이 이미 있어 통과한다.
    if saw_draft(data, folder) and not has_source_change(folder, top):
        return ("승인 ①을 받은 대화라 src/를 고칠 수 없습니다. 문서를 쓰며 읽은 내용이 개발의 요청마다 실립니다. "
                "사용자에게 /clear를 입력한 뒤 \"이어서 해\"라고 하라고 알리고 멈추세요.")
    return None


def reads_rule_file_whole(command):
    """명령이 규칙 파일을 통째로 출력하는지 확인한다. 따옴표 안의 글자는 낱말 하나라 명령으로 보지 않는다."""
    lexer = shlex.shlex(HEREDOC.sub(r"\3", LINE_CONTINUATION.sub(" ", command)), posix=True,
                        punctuation_chars=COMMAND_SEPARATORS)
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    lexer.commenters = ""
    try:
        words = list(lexer)
    except ValueError:
        # 따옴표가 닫히지 않은 명령은 나누지 못한다.
        return False
    name = None
    for word in words:
        if not word.strip(COMMAND_SEPARATORS):
            name = None
        elif name is None:
            if not ENV_ASSIGNMENT.match(word) and word not in COMMAND_PREFIXES:
                name = word
        elif name in WHOLE_FILE_COMMANDS and RULES_FOLDER in word:
            return True
    return False


def rule_file_reason(data):
    """Bash로 규칙 파일을 통째로 출력하는 것을 거절하는 이유. 통과이면 None이다."""
    if not reads_rule_file_whole((data.get("tool_input") or {}).get("command") or ""):
        return None
    return ("Bash로 규칙 파일(.claude/rules/)을 통째로 출력할 수 없습니다. 자동으로 들어오는 규칙과 겹쳐 두 번 실립니다. "
            "Read 도구로 읽으세요. 이미 대화에 들어와 있으면 읽지 않아도 됩니다.")


def saved_output_reason(data):
    """저장된 출력을 범위 없이 읽는 것을 거절하는 이유. 통과이면 None이다."""
    tool_input = data.get("tool_input") or {}
    if SAVED_OUTPUT_FOLDER not in Path(tool_input.get("file_path") or "").parts:
        return None
    if any(tool_input.get(key) is not None for key in READ_RANGE):
        return None
    return ("저장된 출력을 범위 없이 읽을 수 없습니다. 큰 출력이 통째로 다시 실립니다. "
            "Read에 offset과 limit으로 범위를 주거나 grep으로 필요한 줄만 찾으세요.")


def creates_pull_request(command):
    command = HEREDOC.sub(r"\3", LINE_CONTINUATION.sub(" ", command))
    return PR_CREATE.search(QUOTED_OR_COMMENT.sub("_", command)) is not None


def pull_request_reason(data):
    """PR 생성을 거절하는 이유. 통과이면 None이다. 지금 폴더의 브랜치로 판정한다."""
    if not creates_pull_request((data.get("tool_input") or {}).get("command") or ""):
        return None
    folder = data.get("cwd") or "."
    if not in_project(folder) or not TICKET_BRANCH.fullmatch(current_branch(folder)):
        return None
    if Path(git(folder, "rev-parse", "--show-toplevel"), REVIEW_FILE).is_file():
        return None
    return f"리뷰 파일({REVIEW_FILE})이 없어 PR을 만들 수 없습니다. work 스킬의 리뷰를 먼저 하세요."


def reviewer_response_reason(data, response):
    """리뷰어의 응답을 거절하는 이유. 통과이면 None이다."""
    if data.get("agent_type") != REVIEWER or response.lstrip().startswith(NOT_REVIEWED):
        return None
    lines = {line.strip() for line in response.splitlines()}
    missing = [heading for heading in REVIEW_HEADINGS if heading not in lines]
    if not missing:
        return None
    return (f"리뷰 응답에 빠진 제목: {', '.join(missing)}. 정한 형식의 제목을 그대로 넣어 다시 내세요. "
            f"리뷰를 할 수 없으면 응답을 `{NOT_REVIEWED}`으로 시작하고 이유를 적으세요.")


def decide(data):
    """거절이면 훅의 출력(dict)을, 통과이면 None을 돌려준다."""
    if data.get("hook_event_name") == "SubagentStop":
        # auto 모드에서는 응답을 SubagentHandback 호출로 전달해 마지막 응답이 없다.
        response = data.get("last_assistant_message")
        reason = reviewer_response_reason(data, response) if response else None
        return {"decision": "block", "reason": reason} if reason else None
    tool = data.get("tool_name")
    if tool in FILE_TOOLS:
        reason = source_change_reason(data)
    elif tool == "Bash":
        folder = data.get("cwd") or "."
        if in_project(folder):
            remember_draft_session(data, folder)
        reason = rule_file_reason(data) or pull_request_reason(data)
    elif tool == "Read":
        reason = saved_output_reason(data)
    elif tool == "SubagentHandback":
        reason = reviewer_response_reason(data, (data.get("tool_input") or {}).get("message") or "")
    else:
        return None
    if reason is None:
        return None
    return {"hookSpecificOutput": {"hookEventName": "PreToolUse", "permissionDecision": "deny",
                                   "permissionDecisionReason": reason}}


if __name__ == "__main__":
    output = decide(json.load(sys.stdin))
    if output:
        print(json.dumps(output, ensure_ascii=False))
