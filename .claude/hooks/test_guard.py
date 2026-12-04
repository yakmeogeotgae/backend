"""guard.py의 판정을 확인한다. 저장소 최상위에서 실행한다.

    python3 -m unittest discover -s .claude/hooks

기준은 docs/spec/82-approval-hooks.md의 수용 기준이다.
"""
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

GUARD = Path(__file__).resolve().parent / "guard.py"
SPEC = "docs/spec/9-example.md"
SOURCE = "src/main/java/example/Foo.java"


def git(folder, *args):
    subprocess.run(["git", "-C", str(folder), "-c", "user.name=test", "-c", "user.email=test@example.com", *args],
                   check=True, capture_output=True)


def write(root, relative, text=""):
    path = root / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


class GuardTestCase(unittest.TestCase):
    """기본 브랜치의 메인 폴더(main)와 티켓 브랜치의 워크트리(ticket)를 가진 임시 저장소를 만든다."""

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.outer = Path(self._tmp.name).resolve()
        self.main = self.outer / "backend"
        self.main.mkdir()
        git(self.main, "init", "-q", "-b", "develop")
        write(self.main, "docs/project.md", "## Git\n- 기본 브랜치: develop\n")
        write(self.main, SOURCE)
        git(self.main, "add", "-A")
        git(self.main, "commit", "-q", "-m", "init")
        self.ticket = self.outer / "backend-9"
        git(self.main, "worktree", "add", "-q", str(self.ticket), "-b", "feat/9-example")

    def spec(self, status, root=None):
        write(root or self.ticket, SPEC, f"# Spec: 예시\n\n- 상태: {status}\n")

    def run_guard(self, data):
        """훅에 입력을 주고 출력(거절이 아니면 None)을 돌려준다."""
        result = subprocess.run(
            [sys.executable, str(GUARD)], input=json.dumps(data), capture_output=True, text=True, check=True,
            env={**os.environ, "CLAUDE_PROJECT_DIR": str(self.main)})
        return json.loads(result.stdout) if result.stdout.strip() else None

    def reason(self, data):
        """도구 호출을 거절한 이유를 돌려준다. 통과하면 None이다."""
        output = self.run_guard(data)
        if output is None:
            return None
        decision = output["hookSpecificOutput"]
        self.assertEqual("deny", decision["permissionDecision"])
        return decision["permissionDecisionReason"]


class SourceChangeTest(GuardTestCase):
    def change(self, path, tool="Edit", cwd=None):
        key = "notebook_path" if tool == "NotebookEdit" else "file_path"
        return self.reason({"hook_event_name": "PreToolUse", "tool_name": tool, "cwd": str(cwd or self.ticket),
                            "tool_input": {key: str(path)}})

    def test_spec이_초안인_티켓에서_소스를_고치면_거절되고_spec의_경로를_알린다(self):
        self.spec("초안")
        self.assertIn(SPEC, self.change(self.ticket / SOURCE))

    def test_spec이_초안인_티켓에서_없는_폴더에_새_소스를_만들면_거절된다(self):
        self.spec("초안")
        self.assertIsNotNone(self.change(self.ticket / "src/test/java/other/BarTest.java", tool="Write"))

    def test_spec이_초안인_티켓에서_노트북을_고치면_거절된다(self):
        self.spec("초안")
        self.assertIsNotNone(self.change(self.ticket / "src/note.ipynb", tool="NotebookEdit"))

    def test_spec이_승인된_티켓에서_소스를_고치면_통과한다(self):
        self.spec("승인")
        self.assertIsNone(self.change(self.ticket / SOURCE))

    def test_spec이_없는_티켓에서_소스를_고치면_통과한다(self):
        write(self.ticket, "docs/spec/99-other.md", "- 상태: 초안\n")
        self.assertIsNone(self.change(self.ticket / SOURCE))

    def test_기본_브랜치에서_소스를_고치면_거절되고_브랜치의_이름을_알린다(self):
        self.assertIn("develop", self.change(self.main / SOURCE))

    def test_기본_브랜치에서_새_소스를_만들면_거절된다(self):
        self.assertIsNotNone(self.change(self.main / "src/main/java/example/New.java", tool="Write"))

    def test_대화의_폴더가_메인이어도_고치는_파일의_워크트리로_판정한다(self):
        self.spec("승인")
        self.assertIsNone(self.change(self.ticket / SOURCE, cwd=self.main))

    def test_대화의_폴더가_메인이어도_파일의_워크트리의_spec이_초안이면_거절된다(self):
        self.spec("초안")
        self.assertIn(SPEC, self.change(self.ticket / SOURCE, cwd=self.main))

    def test_대화의_폴더가_승인된_워크트리여도_메인의_파일은_기본_브랜치로_판정한다(self):
        self.spec("승인")
        self.assertIsNotNone(self.change(self.main / SOURCE, cwd=self.ticket))

    def test_상대_경로는_대화의_폴더를_기준으로_판정한다(self):
        self.spec("초안")
        self.assertIsNotNone(self.change(SOURCE, cwd=self.ticket))

    def test_소스_밖의_파일은_통과한다(self):
        self.spec("초안")
        for path in ("docs/guide/flow.md", "build.gradle.kts", "docs/src/example.md"):
            with self.subTest(path=path):
                self.assertIsNone(self.change(self.ticket / path))
                self.assertIsNone(self.change(self.main / path))

    def test_저장소_밖의_파일은_통과한다(self):
        self.assertIsNone(self.change(self.outer / "note/src/a.txt", tool="Write"))

    def test_다른_저장소의_기본_브랜치_파일은_통과한다(self):
        other = self.outer / "other"
        other.mkdir()
        git(other, "init", "-q", "-b", "develop")
        write(other, "docs/project.md", "- 기본 브랜치: develop\n")
        self.assertIsNone(self.change(other / "src/a.txt", tool="Write"))

    def test_티켓_브랜치도_기본_브랜치도_아닌_브랜치의_파일은_통과한다(self):
        git(self.ticket, "switch", "-q", "-c", "docs/prepare")
        self.spec("초안")
        self.assertIsNone(self.change(self.ticket / SOURCE))

    def test_브랜치가_없는_상태의_파일은_통과한다(self):
        git(self.ticket, "switch", "-q", "--detach")
        self.spec("초안")
        self.assertIsNone(self.change(self.ticket / SOURCE))


class PullRequestTest(GuardTestCase):
    def run_command(self, command, cwd=None):
        return self.reason({"hook_event_name": "PreToolUse", "tool_name": "Bash", "cwd": str(cwd or self.ticket),
                            "tool_input": {"command": command}})

    def test_리뷰_파일이_없는_티켓_브랜치에서_PR을_만들면_거절되고_이유를_알린다(self):
        for command in (
            "gh pr create --title t --body b",
            "gh pr new --fill",
            "git push -u origin feat/9-example && gh pr create --fill",
            "git status\ngh pr create --fill",
            "GH_PAGER=cat gh pr create --fill",
            "gh pr create \\\n  --fill",
            "gh pr create --body \"$(cat <<'EOF'\n작업의 \"요약\"\nEOF\n)\"",
            "# 리뷰 뒤에 만든다\ngh pr create --fill",
        ):
            with self.subTest(command=command):
                self.assertIn(".review/review.md", self.run_command(command))

    def test_리뷰_파일이_있으면_PR_생성은_통과한다(self):
        write(self.ticket, ".review/review.md", "## 지적\n")
        self.assertIsNone(self.run_command("gh pr create --fill"))

    def test_티켓_브랜치가_아니면_PR_생성은_통과한다(self):
        self.assertIsNone(self.run_command("gh pr create --fill", cwd=self.main))

    def test_명령의_인자나_본문에_든_글자는_통과한다(self):
        for command in (
            "git commit -m 'docs: gh pr create 설명'",
            "git commit -m \"fix: x; gh pr create 거절\"",
            "git commit -F - <<'EOF'\ndocs: 설명\n\ngh pr create를 막는다\nEOF",
            "git commit -m \"$(cat <<'EOF'\n\"따옴표\"\ngh pr create\nEOF\n)\"",
            "echo gh pr create",
            "gh pr view 9",
            "ls # ; gh pr create",
        ):
            with self.subTest(command=command):
                self.assertIsNone(self.run_command(command))


REPORT = "## 대상\nd\n\n## 본 것\n표\n\n## 수용 기준\n표\n\n## 지적\n없음\n"


class ReviewerResponseTest(GuardTestCase):
    def hand_back(self, message, agent="code-reviewer"):
        """auto 모드에서 응답을 전달하는 호출을 거절한 이유. 통과이면 None이다."""
        return self.reason({"hook_event_name": "PreToolUse", "tool_name": "SubagentHandback", "agent_type": agent,
                            "cwd": str(self.ticket), "tool_input": {"message": message}})

    def stop(self, message, agent="code-reviewer"):
        """마지막 응답으로 끝내려 할 때 막은 이유. 통과이면 None이다."""
        output = self.run_guard({"hook_event_name": "SubagentStop", "agent_type": agent, "cwd": str(self.ticket),
                                 "last_assistant_message": message})
        if output is None:
            return None
        self.assertEqual("block", output["decision"])
        return output["reason"]

    def test_제목이_빠진_응답은_거절되고_빠진_제목만_알린다(self):
        for missing in ("## 본 것", "## 수용 기준", "## 지적"):
            response = REPORT.replace(missing, "## 다른 제목")
            for deliver in (self.hand_back, self.stop):
                with self.subTest(missing=missing, deliver=deliver.__name__):
                    reason = deliver(response)
                    self.assertIn(f"빠진 제목: {missing}.", reason)

    def test_제목의_글자가_본문에만_있으면_거절된다(self):
        self.assertIsNotNone(self.hand_back("## 본 것, ## 수용 기준, ## 지적을 적지 못했습니다."))

    def test_세_제목이_모두_있는_응답은_통과한다(self):
        self.assertIsNone(self.hand_back(REPORT))
        self.assertIsNone(self.stop(REPORT))

    def test_리뷰하지_않음으로_시작하는_응답은_통과한다(self):
        self.assertIsNone(self.hand_back("리뷰하지 않음: diff 파일이 비었습니다."))
        self.assertIsNone(self.stop("리뷰하지 않음: diff 파일이 비었습니다."))

    def test_다른_에이전트의_응답은_통과한다(self):
        self.assertIsNone(self.hand_back("DONE", agent="Explore"))
        self.assertIsNone(self.stop("DONE", agent="Explore"))

    def test_마지막_응답이_없는_종료는_통과한다(self):
        # auto 모드의 리뷰어는 응답을 호출로 전달해서 마지막 응답이 없다.
        self.assertIsNone(self.stop(None))


class SettingsTest(GuardTestCase):
    """`.claude/settings.json`의 권한 설정과 훅 연결을 확인한다."""

    def setUp(self):
        super().setUp()
        self.settings = json.loads((GUARD.parent.parent / "settings.json").read_text(encoding="utf-8"))

    def test_push와_PR_생성은_사람에게_묻는다(self):
        for rule in ("Bash(git push:*)", "Bash(git -C * push *)", "Bash(gh pr create:*)", "Bash(gh pr new:*)"):
            with self.subTest(rule=rule):
                self.assertIn(rule, self.settings["permissions"]["ask"])

    def test_차단하는_git_명령은_폴더를_지정한_모양도_차단한다(self):
        deny = self.settings["permissions"]["deny"]
        plain = [rule for rule in deny if rule.startswith("Bash(git ") and not rule.startswith("Bash(git -C ")]
        self.assertTrue(plain)
        for rule in plain:
            with self.subTest(rule=rule):
                self.assertIn(rule.replace("Bash(git ", "Bash(git -C * ", 1), deny)

    def hooks(self, event):
        return [(entry["matcher"], hook["command"])
                for entry in self.settings["hooks"][event] for hook in entry["hooks"]]

    def test_훅은_판정하는_도구와_리뷰어에_연결돼_있다(self):
        [(tools, _)] = self.hooks("PreToolUse")
        self.assertEqual({"Edit", "Write", "NotebookEdit", "Bash", "SubagentHandback"}, set(tools.split("|")))
        [(agent, _)] = self.hooks("SubagentStop")
        self.assertEqual("code-reviewer", agent)

    def run_hook_command(self, project):
        """설정에 적은 명령으로, 메인 폴더(기본 브랜치)의 소스를 고치는 입력을 준다."""
        data = {"hook_event_name": "PreToolUse", "tool_name": "Edit", "cwd": str(self.main),
                "tool_input": {"file_path": str(self.main / SOURCE)}}
        [(_, command)] = self.hooks("PreToolUse")
        return subprocess.run(["sh", "-c", command], input=json.dumps(data), capture_output=True, text=True,
                              env={**os.environ, "CLAUDE_PROJECT_DIR": str(project)})

    def test_대화를_연_폴더에_훅_파일이_있으면_실행한다(self):
        write(self.main, ".claude/hooks/guard.py", GUARD.read_text(encoding="utf-8"))
        self.assertIn('"deny"', self.run_hook_command(self.main).stdout)

    def test_대화를_연_폴더에_훅_파일이_없으면_아무것도_거절하지_않는다(self):
        result = self.run_hook_command(self.main)
        self.assertEqual((0, ""), (result.returncode, result.stdout))


if __name__ == "__main__":
    unittest.main()
