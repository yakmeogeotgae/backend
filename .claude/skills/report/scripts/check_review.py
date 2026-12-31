#!/usr/bin/env python3
"""review-data.js를 검사하고, 통과하면 같은 폴더에 코드 리뷰 화면(code-review.html)을 만든다.

사용(저장소 최상위에서): python3 check_review.py [.review/review-data.js]
검사: 문법, 필수 항목, 지적 수, 결정과 지적의 연결, 옮긴 코드가 실제 파일과 같은지,
spec의 수용 기준이 모두 있는지, 판정과 테스트가 리뷰어 응답과 같은지, 적힌 테스트 이름이 테스트 파일에 있는지,
모든 변경 파일이 커밋 계획의 커밋 하나에만 있는지.
통과하면 커밋 계획의 변경 크기를 세어 같은 폴더의 review-stats.js에 쓴다. 변경 파일은 원격의 대상 브랜치에서
갈라진 지점부터 HEAD까지 바뀐 파일이다. 대상 브랜치는 git 설정 `branch.<지금 브랜치>.gh-merge-base`의 값이고,
설정이 없으면 기본 브랜치(`docs/project.md`)다.
문서 티켓(.review/diff.patch가 바꾼 파일에 테스트 파일도 제품 코드(`src/main/`)도 없는 티켓)은 테스트 이름 대신
`경로:줄`, `경로:시작-끝` 형식의 파일 위치를 근거로 쓸 수 있다. 문서 티켓이 아니어도 spec의 상황 칸이 `[문서]`로 시작하는 기준은
파일 위치를 근거로 쓸 수 있다.
검사는 파일이 저장소 안에 있는지, 줄이 파일 안인지만 본다. 리뷰어가 적은 근거의 줄이 지금 파일 밖이면
마지막 리뷰의 커밋(.review/reviewed-head)에 있던 그 파일에서 다시 본다. 리뷰 뒤에 파일의 줄이 준 경우다.
리뷰할 때의 spec(.review/spec-reviewed.md)과 비교해, 그 뒤에 추가했거나 바꾼 수용 기준은 '확인 못 함'만 허용한다.
테스트가 수용 기준을 제대로 검증하는지, 통과하는지는 확인하지 않는다.
종료 코드: 0 통과, 1 문제 있음.
"""
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

REQUIRED = ["title", "verdict", "summary", "decisions", "reviewerCounts", "findings",
            "notSeen", "acceptance", "decidedByAI", "checks", "commits", "onApprove"]
HANDLINGS = ["정해 주세요", "반영함", "반영 안 함"]
SCREEN = Path(__file__).resolve().parent.parent / "assets" / "code-review.html"


def check(data, root=Path(".")):
    problems = [f"빠진 항목: {key}" for key in REQUIRED if data.get(key) is None]
    findings = data.get("findings") or []
    counts = data.get("reviewerCounts") or {}
    for severity, key in (("차단", "block"), ("권고", "advice")):
        shown = sum(1 for f in findings if f.get("severity") == severity)
        if counts.get(key) != shown:
            problems.append(f"{severity} 수가 다름: 리뷰어 {counts.get(key)}, 화면 {shown}")

    asked = {q.get("finding") for q in data.get("decisions") or []}
    for finding in findings:
        name = finding.get("id")
        if finding.get("severity") not in ("차단", "권고"):
            problems.append(f"{name}: severity는 차단 또는 권고")
        if finding.get("handling") not in HANDLINGS:
            problems.append(f"{name}: handling은 {', '.join(HANDLINGS)} 중 하나")
        if finding.get("handling") == "정해 주세요" and name not in asked:
            problems.append(f"{name}: '정해 주세요'인데 decisions에 없음")
        problems += check_excerpt(name, finding.get("code"), root)
    return problems + check_acceptance(data, root)


SKIP_DIRS = {".git", ".claude", ".review", ".explain", "docs", "node_modules", "build", "dist", "target", "out"}
VERDICTS = ("확인함", "확인 못 함")


def acceptance_rows(markdown):
    """`## 수용 기준` 절의 표에서 {번호: 칸 목록}을 읽는다."""
    section = re.search(r"^## 수용 기준[^\n]*\n(.*?)(?=^## |\Z)", markdown, re.M | re.S)
    rows = {}
    for line in (section.group(1).splitlines() if section else []):
        if not line.strip().startswith("|"):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if cells[0] not in ("번호", "") and not set(cells[0]) <= set("-: "):
            rows[cells[0]] = cells
    return rows


def is_test_path(relative):
    """경로에 test나 spec이 들어간 파일이다. 문서와 빌드 결과의 폴더 아래는 뺀다."""
    relative = Path(relative)
    return not any(part in SKIP_DIRS for part in relative.parts[:-1]) and bool(re.search(r"test|spec", str(relative), re.I))


def test_sources(root):
    """테스트 파일의 내용."""
    sources = []
    for folder, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        for file in files:
            path = Path(folder, file)
            if is_test_path(path.relative_to(root)) and path.stat().st_size < 1_000_000:
                sources.append(path.read_text(encoding="utf-8", errors="replace"))
    return sources


LOCATION = re.compile(r"^(.+):(\d+)(?:-(\d+))?$")


def is_product_path(relative):
    """저장소 최상위의 `src/main/` 아래에 있는 파일이다."""
    return relative.startswith("src/main/")


def is_doc_ticket(root):
    """.review/diff.patch가 바꾼 파일이 있고 그중에 테스트 파일도 제품 코드도 없는 티켓이다. diff.patch가 없으면 아니다."""
    patch = root / ".review" / "diff.patch"
    if not patch.is_file():
        return False
    changed = re.findall(r'^diff --git .+ "?b/(.+?)"?$', patch.read_text(encoding="utf-8", errors="replace"), re.M)
    return bool(changed) and not any(is_test_path(path) or is_product_path(path) for path in changed)


def is_doc_criterion(cells):
    """spec의 수용 기준 줄에서 상황 칸이 `[문서]`로 시작한다."""
    return len(cells) > 1 and cells[1].startswith("[문서]")


def lines_at_review(relative, root):
    """마지막 리뷰의 커밋(.review/reviewed-head)에 있던 파일의 줄 수. 커밋이나 그 파일을 읽지 못하면 None."""
    head = root / ".review" / "reviewed-head"
    if not head.is_file():
        return None
    commit = head.read_text(encoding="utf-8", errors="replace").strip()
    if not re.fullmatch(r"[0-9a-f]{7,64}", commit):
        return None
    try:
        shown = subprocess.run(["git", "-C", str(root), "show", f"{commit}:{relative}"], capture_output=True)
    except OSError:
        return None
    return len(shown.stdout.decode("utf-8", errors="replace").splitlines()) if shown.returncode == 0 else None


def check_location(name, location, root, by_reviewer=False):
    """`경로:줄`이나 `경로:시작-끝`의 파일이 저장소 안에 있고 줄이 파일 안인지 본다.

    리뷰어가 적은 근거(by_reviewer)는 줄이 지금 파일 밖이어도 마지막 리뷰의 커밋에 있던 그 파일 안이면 통과한다.
    """
    found = LOCATION.match(location)
    path = (root / found.group(1)).resolve()
    if not path.is_file() or not path.is_relative_to(root.resolve()):
        return [f"{name}: 근거의 파일이 없음 (저장소 최상위부터의 경로를 적는다): {location}"]
    start = int(found.group(2))
    end = int(found.group(3) or start)
    total = len(path.read_text(encoding="utf-8", errors="replace").splitlines())
    if start < 1 or end < start:
        return [f"{name}: 근거의 줄이 파일 밖: {location} (파일은 {total}줄)"]
    if end > total:
        reviewed = lines_at_review(found.group(1), root) if by_reviewer else None
        if reviewed is None:
            return [f"{name}: 근거의 줄이 파일 밖: {location} (파일은 {total}줄)"]
        if end > reviewed:
            return [f"{name}: 근거의 줄이 파일 밖: {location} (파일은 {total}줄, 마지막 리뷰의 커밋에서는 {reviewed}줄)"]
    return []


def title_line(markdown):
    return next((line.strip() for line in markdown.splitlines() if line.startswith("# ")), "")


def reviewed_rows(data, root):
    """리뷰어 응답들의 수용 기준 표를 합친다. 뒤의 응답(추가 리뷰)이 앞의 것을 덮는다."""
    rows, problems = {}, []
    for name in data.get("reviewFiles") or [".review/review.md"]:
        response = root / name
        if response.is_file():
            rows.update(acceptance_rows(response.read_text(encoding="utf-8")))
        else:
            problems.append(f"리뷰어 응답이 없음: {name}")
    return (None if problems else rows), problems


def check_acceptance(data, root):
    items = data.get("acceptance") or []
    if "spec" not in data:
        return ["빠진 항목: spec (spec이 없는 티켓은 null)"]
    if data["spec"] is None:
        return ["spec이 null이면 acceptance는 빈 배열"] if items else []
    spec = root / data["spec"]
    if not spec.is_file():
        return [f"spec 파일이 없음: {data['spec']}"]

    spec_text = spec.read_text(encoding="utf-8")
    current = acceptance_rows(spec_text)
    expected = list(current)
    listed = [str(a.get("id")) for a in items]
    problems = [] if expected else ["spec에서 수용 기준 표를 찾지 못함"]
    problems += [f"spec의 수용 기준이 빠짐: {i}" for i in expected if i not in listed]
    problems += [f"spec에 없는 수용 기준: {i}" for i in listed if expected and i not in expected]
    problems += [f"수용 기준이 두 번 있음: {i}" for i in sorted(set(listed)) if listed.count(i) > 1]

    reviewed, missing = reviewed_rows(data, root)
    problems += missing

    snapshot = root / ".review" / "spec-reviewed.md"
    at_review = None
    if snapshot.is_file():
        snapshot_text = snapshot.read_text(encoding="utf-8")
        if title_line(snapshot_text) == title_line(spec_text):
            at_review = acceptance_rows(snapshot_text)
        else:
            problems.append("리뷰할 때의 spec이 다른 문서임: .review/spec-reviewed.md")

    sources = test_sources(root)
    doc_ticket = is_doc_ticket(root)
    for item in items:
        name, verdict, tests = item.get("id"), item.get("verdict"), item.get("tests") or []
        added = item.get("addedAfterReview") or []
        if verdict not in VERDICTS:
            problems.append(f"{name}: verdict는 {' 또는 '.join(VERDICTS)}")
        if verdict == "확인함" and not tests:
            problems.append(f"{name}: 확인함인데 테스트가 없음")
        if verdict == "확인 못 함" and not item.get("reason"):
            problems.append(f"{name}: 확인 못 함의 이유(reason)가 필요함")
        # 마지막 리뷰 뒤에 추가했거나 바꾼 기준은 리뷰어가 보지 못한 것이다.
        unseen = at_review is not None and name in current and current[name] != at_review.get(name)
        if unseen:
            if verdict != "확인 못 함" or tests:
                problems.append(f"{name}: 리뷰 뒤에 추가했거나 바꾼 기준은 verdict가 '확인 못 함'이고 tests가 비어야 함. 테스트는 addedAfterReview에 적는다")
        elif reviewed is not None:
            row = reviewed.get(name)
            if row is None or len(row) < 3:
                hint = "" if at_review is not None else " (리뷰 뒤에 추가한 기준이면 .review/spec-reviewed.md가 필요함)"
                problems.append(f"{name}: 리뷰어 응답의 수용 기준 표에 없음{hint}")
            else:
                if not row[2].startswith(str(verdict)):
                    problems.append(f"{name}: 판정이 리뷰어 응답과 다름 (리뷰어: {row[2]})")
                if set(re.findall(r"`([^`]+)`", row[1])) != set(tests):
                    problems.append(f"{name}: 테스트가 리뷰어 응답과 다름. 리뷰 뒤에 추가한 것은 addedAfterReview에 적는다")
        accepts_location = doc_ticket or is_doc_criterion(current.get(name, []))
        for test, by_reviewer in [(test, True) for test in tests] + [(test, False) for test in added]:
            if accepts_location and LOCATION.match(test):
                problems += check_location(name, test, root, by_reviewer)
                continue
            pattern = re.compile(r"(?<!\w)" + re.escape(test) + r"(?!\w)")
            if not any(pattern.search(text) for text in sources):
                problems.append(f"{name}: 테스트 파일에서 찾지 못함: {test}")
    return problems


def git(root, *args):
    done = subprocess.run(["git", "-C", str(root), *args], capture_output=True)
    return done.stdout.decode("utf-8", errors="replace") if done.returncode == 0 else None


def target_branch(root):
    """PR이 병합될 브랜치. 앞 티켓의 작업 브랜치를 기록했으면 그것이고, 아니면 기본 브랜치다. 읽지 못하면 None."""
    branch = (git(root, "symbolic-ref", "--quiet", "--short", "HEAD") or "").strip()
    recorded = (git(root, "config", f"branch.{branch}.gh-merge-base") or "").strip() if branch else ""
    if recorded:
        return recorded
    project = root / "docs" / "project.md"
    found = re.search(r"^- 기본 브랜치:[ \t]*(\S+)", project.read_text(encoding="utf-8"), re.M) if project.is_file() else None
    return found.group(1) if found else None


def changed_files(root):
    """({경로: (추가한 줄, 삭제한 줄)}, 문제 목록). 바이너리 파일의 줄 수는 0이다."""
    target = target_branch(root)
    if target is None:
        return None, ["변경 크기를 세지 못함: docs/project.md에 '- 기본 브랜치: <이름>' 줄이 없음"]
    base = git(root, "merge-base", f"origin/{target}", "HEAD")
    if base is None:
        return None, [f"변경 크기를 세지 못함: origin/{target}에서 갈라진 지점을 읽지 못함"]
    # -z는 한글 경로를 따옴표로 감싸지 않게 한다.
    numstat = git(root, "diff", "--numstat", "--no-renames", "-z", base.strip(), "HEAD")
    if numstat is None:
        return None, ["변경 크기를 세지 못함: git diff가 실패함"]
    changed = {}
    for record in filter(None, numstat.split("\0")):
        added, deleted, path = record.split("\t", 2)
        changed[path] = tuple(0 if n == "-" else int(n) for n in (added, deleted))
    return changed, []


def size(paths, changed):
    found = [changed[p] for p in paths if p in changed]
    return {"files": len(found), "added": sum(a for a, _ in found), "deleted": sum(d for _, d in found)}


def check_commits(data, root):
    """(review-stats.js에 쓸 값, 문제 목록)."""
    commits = data.get("commits") or []
    problems = [f"커밋 계획의 files는 경로의 목록이어야 함: {c.get('title')}" for c in commits
                if not isinstance(c.get("files"), list) or not all(isinstance(p, str) for p in c["files"])]
    if problems:
        return None, problems
    changed, problems = changed_files(root)
    if problems:
        return None, problems
    planned = [p for c in commits for p in c["files"]]
    problems += [f"변경 파일이 커밋 계획에 없음: {p}" for p in changed if p not in planned]
    problems += [f"커밋 계획에 두 번 있는 경로: {p}" for p in sorted(set(planned)) if planned.count(p) > 1]
    stats = {"total": size(changed, changed),
             "commits": [{**size(c["files"], changed), "missing": [p for p in c["files"] if p not in changed]}
                         for c in commits]}
    return stats, problems


def check_excerpt(name, code, root):
    if not code:
        return []
    path = root / code.get("file", "")
    if not path.is_file():
        return [f"{name}: 코드의 파일이 없음 (저장소 최상위부터의 경로를 적는다): {code.get('file')}"]
    start, lines = code.get("start"), code.get("lines") or []
    if not isinstance(start, int) or start < 1 or not lines:
        return [f"{name}: code.start와 code.lines가 필요함"]
    actual = path.read_text(encoding="utf-8", errors="replace").splitlines()[start - 1:start - 1 + len(lines)]
    for offset, line in enumerate(lines):
        if offset >= len(actual) or actual[offset].rstrip() != line.rstrip():
            return [f"{name}: 옮긴 코드가 파일과 다름: {code['file']}:{start + offset}"]
    outside = [n for n in code.get("mark") or [] if not start <= n < start + len(lines)]
    return [f"{name}: 표시할 줄이 옮긴 범위 밖: {outside}"] if outside else []


def main(argv):
    path = Path(argv[0] if argv else ".review/review-data.js")
    if not path.is_file():
        print(f"파일이 없습니다: {path}", file=sys.stderr)
        return 1
    body = re.sub(r"^\s*window\.REVIEW\s*=\s*|;\s*$", "", path.read_text(encoding="utf-8"))
    try:
        data = json.loads(body)
    except json.JSONDecodeError as error:
        print(f"문법 오류: {error.lineno}번째 줄 {error.colno}번째 칸: {error.msg}", file=sys.stderr)
        return 1
    stats, commit_problems = check_commits(data, Path("."))
    problems = check(data) + commit_problems
    for problem in problems:
        print(problem, file=sys.stderr)
    if problems:
        print("화면을 만들지 않았습니다.", file=sys.stderr)
        return 1
    (path.parent / "review-stats.js").write_text(
        f"window.REVIEW_STATS = {json.dumps(stats, ensure_ascii=False)};\n", encoding="utf-8")
    screen = path.parent / "code-review.html"
    shutil.copyfile(SCREEN, screen)
    print(f"통과. 화면: {screen.resolve()}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
