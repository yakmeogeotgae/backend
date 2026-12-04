#!/usr/bin/env python3
"""승인과 흐름을 어기는 Claude의 도구 호출을 거절하는 훅. `.claude/settings.json`이 부른다.

표준 입력의 훅 데이터(JSON)를 읽는다. 거절이면 표준 출력에 JSON을 쓰고, 통과이면 아무것도 쓰지 않는다.
훅이 실패하면 Claude Code는 도구 호출을 막지 않는다.
"""
import json
import os
import re
import subprocess
import sys
from pathlib import Path

TICKET_BRANCH = re.compile(r"[a-z]+/(\d+)-.+")
FILE_TOOLS = ("Edit", "Write", "NotebookEdit")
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
    # 절대 경로끼리 비교하지 않는다. 한글 폴더 이름은 같은 폴더도 글자의 조합 방식이 다른 경우가 있다.
    inside = Path(git(folder, "rev-parse", "--show-prefix") or ".") / target.relative_to(folder)
    if inside.parts[0] != "src":
        return None
    branch = current_branch(folder)
    if branch == base_branch(top):
        return (f"기본 브랜치({branch})에서는 src/를 고칠 수 없습니다. "
                "/next로 티켓의 워크트리를 만들고 거기서 고치세요.")
    ticket = TICKET_BRANCH.fullmatch(branch)
    if not ticket:
        return None
    for spec in Path(top).glob(f"docs/spec/{ticket.group(1)}-*.md"):
        if "- 상태: 초안" in spec.read_text(encoding="utf-8").splitlines():
            return (f"승인 ① 전이라 src/를 고칠 수 없습니다. docs/spec/{spec.name}의 상태가 초안입니다. "
                    "승인을 받고 상태를 승인으로 바꾼 뒤에 고치세요.")
    return None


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
        reason = pull_request_reason(data)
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
