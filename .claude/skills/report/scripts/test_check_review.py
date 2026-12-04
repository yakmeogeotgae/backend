"""check_review.py의 수용 기준 검사를 확인한다. 저장소 최상위에서 실행한다.

    python3 -m unittest discover -s .claude/skills/report/scripts

기준은 docs/spec/33-doc-ticket-review-check.md, docs/spec/51-small-cleanup.md, docs/spec/73-require-test-evidence.md의 수용 기준이다.
"""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from check_review import check  # noqa: E402

DOC = "docs/guide/flow.md"
TEST_FILE = "src/test/java/example/FooTest.java"
TEST_NAME = "처음 주문하면 주문이 저장된다"
PRODUCT_FILE = "src/main/java/example/Foo.java"
PRODUCT_RESOURCE = "src/main/resources/application.yml"

SPEC = """# Spec: 예시

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 상황 | 결과 |
"""

MARKED_SPEC = SPEC.replace("| AC-1 | 상황 |", "| AC-1 | [문서] 상황 |")


def patch_of(*paths):
    return "".join(f"diff --git a/{p} b/{p}\n--- a/{p}\n+++ b/{p}\n" for p in paths)


class CheckAcceptanceTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.outer = Path(self._tmp.name)
        self.root = self.outer / "repo"
        self.root.mkdir()
        self.write("docs/spec/9-example.md", SPEC)
        self.write(DOC, "".join(f"{n}번째 줄\n" for n in range(1, 11)))

    def write(self, relative, text):
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def problems(self, evidence, changed=(DOC,), diff=True):
        """AC-1을 `확인함`과 evidence로 보고한 데이터를 검사하고 문제 목록을 돌려준다."""
        self.write(".review/review.md",
                   f"## 수용 기준\n| 번호 | 확인하는 테스트 | 판정 |\n|---|---|---|\n| AC-1 | `{evidence}` | 확인함 |\n")
        if diff:
            self.write(".review/diff.patch", patch_of(*changed))
        data = {
            "title": "t", "verdict": "v", "summary": [], "decisions": [], "reviewerCounts": {"block": 0, "advice": 0},
            "findings": [], "notSeen": [], "decidedByAI": [], "checks": [], "commits": [], "onApprove": "o",
            "spec": "docs/spec/9-example.md", "reviewFiles": [".review/review.md"],
            "acceptance": [{"id": "AC-1", "behavior": "b", "tests": [evidence], "verdict": "확인함"}],
        }
        return check(data, self.root)

    def test_문서_티켓에서_파일의_한_줄을_근거로_적으면_통과한다(self):
        self.assertEqual([], self.problems(f"{DOC}:3"))

    def test_문서_티켓에서_파일의_줄_범위를_근거로_적으면_통과한다(self):
        self.assertEqual([], self.problems(f"{DOC}:3-10"))

    def test_문서_티켓에서_없는_파일을_근거로_적으면_거절된다(self):
        problems = self.problems("docs/guide/none.md:1")
        self.assertTrue(any("근거의 파일이 없음" in p for p in problems), problems)

    def test_문서_티켓에서_저장소_밖의_파일을_근거로_적으면_거절된다(self):
        (self.outer / "outside.md").write_text("밖의 파일\n", encoding="utf-8")
        problems = self.problems("../outside.md:1")
        self.assertTrue(any("근거의 파일이 없음" in p for p in problems), problems)

    def test_문서_티켓에서_파일_밖의_줄을_근거로_적으면_거절된다(self):
        for evidence in (f"{DOC}:0", f"{DOC}:11", f"{DOC}:3-11", f"{DOC}:5-3"):
            with self.subTest(evidence=evidence):
                problems = self.problems(evidence)
                self.assertTrue(any("근거의 줄이 파일 밖" in p for p in problems), problems)

    def test_문서_티켓에서_위치_형식이_아닌_없는_테스트_이름은_거절된다(self):
        problems = self.problems(TEST_NAME)
        self.assertTrue(any("테스트 파일에서 찾지 못함" in p for p in problems), problems)

    def test_테스트_파일을_바꾼_티켓에서_위치만_근거로_적으면_거절된다(self):
        self.write(TEST_FILE, f'void "{TEST_NAME}"() {{}}\n')
        problems = self.problems(f"{DOC}:3", changed=(DOC, TEST_FILE))
        self.assertTrue(any("테스트 파일에서 찾지 못함" in p for p in problems), problems)

    def test_테스트_파일을_바꾼_티켓에서_테스트_파일에_있는_이름은_통과한다(self):
        self.write(TEST_FILE, f'void "{TEST_NAME}"() {{}}\n')
        self.assertEqual([], self.problems(TEST_NAME, changed=(DOC, TEST_FILE)))

    def test_diff_patch가_없으면_위치만_근거로_적어도_거절된다(self):
        problems = self.problems(f"{DOC}:3", diff=False)
        self.assertTrue(any("테스트 파일에서 찾지 못함" in p for p in problems), problems)

    def mixed_ticket_problems(self, evidence, spec=MARKED_SPEC):
        """테스트 파일을 바꾼 티켓에서 spec을 바꿔 넣고 evidence로 보고한 문제 목록을 돌려준다."""
        self.write("docs/spec/9-example.md", spec)
        self.write(TEST_FILE, f'void "{TEST_NAME}"() {{}}\n')
        return self.problems(evidence, changed=(DOC, TEST_FILE))

    def test_테스트_파일을_바꾼_티켓에서_문서_기준의_위치_근거는_통과한다(self):
        for evidence in (f"{DOC}:3", f"{DOC}:3-10"):
            with self.subTest(evidence=evidence):
                self.assertEqual([], self.mixed_ticket_problems(evidence))

    def test_테스트_파일을_바꾼_티켓에서_문서_기준의_없는_파일과_저장소_밖의_파일은_거절된다(self):
        (self.outer / "outside.md").write_text("밖의 파일\n", encoding="utf-8")
        for evidence in ("docs/guide/none.md:1", "../outside.md:1"):
            with self.subTest(evidence=evidence):
                problems = self.mixed_ticket_problems(evidence)
                self.assertTrue(any("근거의 파일이 없음" in p and evidence in p for p in problems), problems)

    def test_테스트_파일을_바꾼_티켓에서_문서_기준의_파일_밖의_줄은_거절된다(self):
        for evidence in (f"{DOC}:0", f"{DOC}:11", f"{DOC}:3-11", f"{DOC}:5-3"):
            with self.subTest(evidence=evidence):
                problems = self.mixed_ticket_problems(evidence)
                self.assertTrue(any("근거의 줄이 파일 밖" in p and evidence in p for p in problems), problems)

    def test_리뷰_뒤에_문서_표시를_붙인_기준을_확인함으로_보고하면_거절된다(self):
        self.write(".review/spec-reviewed.md", SPEC)
        problems = self.mixed_ticket_problems(f"{DOC}:3")
        self.assertTrue(any("리뷰 뒤에 추가했거나 바꾼 기준" in p for p in problems), problems)

    def test_다른_기준에_문서_표시가_있어도_표시_없는_기준의_위치_근거는_거절된다(self):
        spec = SPEC + "| AC-2 | [문서] 상황 | 결과 |\n"
        problems = self.mixed_ticket_problems(f"{DOC}:3", spec=spec)
        self.assertIn(f"AC-1: 테스트 파일에서 찾지 못함: {DOC}:3", problems)

    def product_ticket_problems(self, evidence, changed=PRODUCT_FILE, spec=SPEC):
        """테스트 파일은 그대로 두고 제품 코드를 바꾼 티켓에서 evidence로 보고한 문제 목록을 돌려준다."""
        self.write("docs/spec/9-example.md", spec)
        self.write(TEST_FILE, f'void "{TEST_NAME}"() {{}}\n')
        return self.problems(evidence, changed=(DOC, changed))

    def test_제품_코드를_바꾼_티켓에서_위치만_근거로_적으면_거절된다(self):
        for changed in (PRODUCT_FILE, PRODUCT_RESOURCE):
            with self.subTest(changed=changed):
                problems = self.product_ticket_problems(f"{DOC}:3", changed=changed)
                self.assertIn(f"AC-1: 테스트 파일에서 찾지 못함: {DOC}:3", problems)

    def test_제품_코드를_바꾼_티켓에서_바꾸지_않은_테스트_파일의_이름은_통과한다(self):
        self.assertEqual([], self.product_ticket_problems(TEST_NAME))

    def test_제품_코드를_바꾼_티켓에서_문서_기준의_위치_근거는_통과한다(self):
        self.assertEqual([], self.product_ticket_problems(f"{DOC}:3", spec=MARKED_SPEC))


if __name__ == "__main__":
    unittest.main()
