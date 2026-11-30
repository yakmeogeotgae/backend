#!/usr/bin/env python3
"""마크다운 보고와 문서를 읽기 쉬운 HTML 하나로 만들어 브라우저로 연다.

사용: python3 render.py --title 제목 [--out 파일] [--badge 글자[=ok|warn|bad]]...
                        [--fold 제목]... [--plain] [--no-open] 파일...

- 파일 하나가 탭 하나다. 첫 파일이 .review/의 보고이면 맨 위의 요약으로 보여 준다. .diff와 .patch는 diff로 보여 준다.
- 탭의 문서는 마크다운에 적힌 그대로 렌더링만 한다. 글은 요약하거나 고치지 않고,
  모르는 문법은 글자 그대로 남긴다. 양식 표와 강조는 맨 위의 요약에만 쓴다.
- --fold에 준 제목의 절(## 제목)은 접어 둔다.
- 종료 코드: 0 성공, 1 입력 오류, 2 HTML은 만들었지만 브라우저를 열지 못함.
"""
import argparse
import html
import re
import sys
import webbrowser
from pathlib import Path

TEMPLATE = Path(__file__).resolve().parent.parent / "assets" / "template.html"

# 사람이 먼저 봐야 하는 절. 내용이 "없음"이 아니면 강조한다.
ATTENTION = ("정해 주세요", "정해야 할 것", "보지 못한 항목", "승인하면")
# 눈에 띄게 표시하는 말. 코드 안에서는 바꾸지 않는다.
MARKS = (("[차단]", "bad"), ("[권고]", "warn"), ("확인 못 함", "warn"), ("(추천)", "ok"))

FENCE = re.compile(r"^(\s*)(`{3,}|~{3,})\s*([\w+-]*)\s*$")
HEADING = re.compile(r"^(#{1,6})\s+(.*)$")
ITEM = re.compile(r"^(\s*)([-*+]|\d+[.)])\s+(.*)$")
TABLE_SEPARATOR = re.compile(r"^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)*\|?\s*$")
RULE = re.compile(r"^\s*([-*_])(\s*\1){2,}\s*$")
CODE_SPAN = re.compile(r"(`+)(.+?)\1")
LINK = re.compile(r"\[([^\]]+)\]\(([^)\s]+)\)")


def inline(text):
    """한 줄 안의 문법. 모든 글자는 먼저 이스케이프한다."""
    spans = []

    def keep(fragment):
        spans.append(fragment)
        return f"\x00{len(spans) - 1}\x00"

    def link(match):
        label, url = match.group(1), match.group(2)
        # 안전한 주소만 링크로 만든다. 그 밖에는 글자 그대로 남긴다.
        if re.match(r"^(https?://|mailto:|#)", url) or not re.match(r"^[a-zA-Z][\w+.-]*:", url):
            return keep(f'<a href="{html.escape(url)}">{html.escape(label)}</a>')
        return match.group(0)

    text = text.replace("\x00", "")
    text = CODE_SPAN.sub(lambda m: keep(f"<code>{html.escape(m.group(2))}</code>"), text)
    text = LINK.sub(link, text)
    text = html.escape(text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    for word, kind in MARKS:
        text = text.replace(word, f'<span class="mark {kind}">{word}</span>')
    while "\x00" in text:
        text = re.sub(r"\x00(\d+)\x00", lambda m: spans[int(m.group(1))], text)
    return text


def split_row(line):
    """표의 한 줄을 칸으로 나눈다. 백틱 안의 | 와 \\| 는 나누지 않는다."""
    s = line.strip()
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|") and not s.endswith("\\|"):
        s = s[:-1]
    cells, current, in_code, i = [], "", False, 0
    while i < len(s):
        if s[i] == "\\" and s[i + 1:i + 2] == "|":
            current += "|"
            i += 2
            continue
        if s[i] == "`":
            in_code = not in_code
        if s[i] == "|" and not in_code:
            cells.append(current.strip())
            current = ""
        else:
            current += s[i]
        i += 1
    cells.append(current.strip())
    return cells


def render_table(header, rows):
    width = max([len(header)] + [len(r) for r in rows])

    def row(cells, tag):
        cells = cells + [""] * (width - len(cells))
        return "<tr>" + "".join(f"<{tag}>{inline(c)}</{tag}>" for c in cells) + "</tr>"

    # 첫 칸이 짧은 번호나 이름이면 줄을 바꾸지 않는다.
    short = " short-first" if rows and all(len(r[0]) <= 8 for r in rows) else ""
    return (f'<div class="table"><table class="grid{short}"><thead>' + row(header, "th")
            + "</thead><tbody>" + "".join(row(r, "td") for r in rows) + "</tbody></table></div>")


LABEL = re.compile(r"^([^:\n]{1,14}):(?:[ \t]+(.*))?$", re.S)


def render_labels(items):
    """모두 "라벨: 값"인 한 단계 목록이면 라벨과 값을 두 칸으로 보여 준다. 아니면 None."""
    # 한 줄뿐이면 문서 머리말의 "상태"만 표로 만든다.
    single = len(items) == 1 and items[0][2].startswith("상태:")
    if (len(items) < 2 and not single) or len({indent for indent, _, _ in items}) != 1:
        return None
    rows = []
    for _, marker, text in items:
        first, _, rest = text.partition("\n")
        found = LABEL.match(first)
        if marker[0].isdigit() or first.startswith("[") or not found or found.group(1).count("`") % 2:
            return None
        value = [v for v in [found.group(2) or ""] + (rest.split("\n") if rest else []) if v]
        rows.append(f"<div><dt>{inline(found.group(1))}</dt><dd>{'<br>'.join(inline(v) for v in value)}</dd></div>")
    return '<dl class="labels">' + "".join(rows) + "</dl>"


def render_list(items):
    """items: [(들여쓰기, 표시, 글)]. 들여쓰기로 중첩을 만든다."""
    out, stack = [], []  # stack: [(들여쓰기, 태그)]
    for indent, marker, text in items:
        tag = "ol" if marker[0].isdigit() else "ul"
        while stack and indent < stack[-1][0]:
            out.append(f"</li></{stack.pop()[1]}>")
        if stack and indent == stack[-1][0] and tag != stack[-1][1]:
            out.append(f"</li></{stack.pop()[1]}>")
        if not stack or indent > stack[-1][0]:
            start = ""
            if tag == "ol" and int(marker[:-1]) != 1:
                start = f' start="{int(marker[:-1])}"'
            out.append(f"<{tag}{start}><li>")
            stack.append((indent, tag))
        else:
            out.append("</li><li>")
        box = re.match(r"^\[([ xX])\]\s*(.*)$", text, re.S)
        if box:
            out.append("☐ " if box.group(1) == " " else "☑ ")
            text = box.group(2)
        out.append("<br>".join(inline(t) for t in text.split("\n")))
    while stack:
        out.append(f"</li></{stack.pop()[1]}>")
    return "".join(out)


def starts_table(lines, i):
    return ("|" in lines[i] and i + 1 < len(lines) and "|" in lines[i + 1]
            and bool(TABLE_SEPARATOR.match(lines[i + 1])))


def starts_block(lines, i):
    line = lines[i]
    return bool(FENCE.match(line) or HEADING.match(line) or ITEM.match(line) or RULE.match(line)
                or line.lstrip().startswith(">") or starts_table(lines, i))


def render_blocks(lines, labels=True):
    """제목을 포함한 본문을 HTML 조각의 목록으로 바꾼다. [(제목 수준 또는 0, 제목, HTML)]"""
    out, i = [], 0
    while i < len(lines):
        line = lines[i]
        if not line.strip():
            i += 1
            continue

        fence = FENCE.match(line)
        if fence:
            indent, mark = len(fence.group(1)), fence.group(2)
            body = []
            i += 1
            while i < len(lines) and not (lines[i].strip().startswith(mark)
                                          and not lines[i].strip().strip(mark[0])):
                body.append(lines[i][indent:] if lines[i][:indent].isspace() else lines[i])
                i += 1
            i += 1
            out.append((0, "", "<pre><code>" + html.escape("\n".join(body)) + "</code></pre>"))
            continue

        heading = HEADING.match(line)
        if heading:
            level, title = len(heading.group(1)), heading.group(2).strip()
            out.append((level, title, f"<h{level}>{inline(title)}</h{level}>"))
            i += 1
            continue

        if starts_table(lines, i):
            header = split_row(line)
            i += 2
            rows = []
            while i < len(lines) and lines[i].strip() and "|" in lines[i]:
                rows.append(split_row(lines[i]))
                i += 1
            out.append((0, "", render_table(header, rows)))
            continue

        if RULE.match(line):
            out.append((0, "", "<hr>"))
            i += 1
            continue

        if ITEM.match(line):
            items = []
            while i < len(lines):
                item = ITEM.match(lines[i])
                if item:
                    items.append((len(item.group(1)), item.group(2), item.group(3)))
                    i += 1
                elif lines[i].startswith((" ", "\t")) and lines[i].strip() and not FENCE.match(lines[i]):
                    indent, marker, text = items[-1]
                    items[-1] = (indent, marker, text + "\n" + lines[i].strip())
                    i += 1
                else:
                    break
            out.append((0, "", (render_labels(items) if labels else None) or render_list(items)))
            continue

        if line.lstrip().startswith(">"):
            quote = []
            while i < len(lines) and lines[i].lstrip().startswith(">"):
                quote.append(re.sub(r"^\s*>\s?", "", lines[i]))
                i += 1
            out.append((0, "", "<blockquote>" + "<br>".join(inline(q) for q in quote) + "</blockquote>"))
            continue

        paragraph = [line]
        i += 1
        while i < len(lines) and lines[i].strip() and not starts_block(lines, i):
            paragraph.append(lines[i])
            i += 1
        out.append((0, "", "<p>" + "<br>".join(inline(p) for p in paragraph) + "</p>"))
    return out


def render_plain(source):
    """마크다운에 적힌 모양 그대로 렌더링한다."""
    lines = source.replace("\r\n", "\n").split("\n")
    return "".join(fragment for _, _, fragment in render_blocks(lines, labels=False))


def render_markdown(source, prefix="p0", folds=()):
    """(본문 HTML, 목차 [(id, 제목, 강조 여부)])를 돌려준다."""
    lines = source.replace("\r\n", "\n").split("\n")
    front = ""
    # 머리말(--- 사이)은 코드 블록으로 보여 준다.
    if lines and lines[0] == "---" and "---" in lines[1:]:
        end = lines.index("---", 1)
        front = "<pre><code>" + html.escape("\n".join(lines[1:end])) + "</code></pre>"
        lines = lines[end + 1:]

    intro, cards = [front], []  # cards: [(제목, [HTML])]
    in_item = False
    for level, title, fragment in render_blocks(lines):
        if in_item and level in (1, 2, 3):
            cards[-1][1].append("</div>")
            in_item = False
        if level == 2:
            cards.append((title, []))
        elif level == 1 and cards:
            cards.append(("", [fragment]))
        elif level == 3 and cards and cards[-1][0]:
            level_mark = re.match(r"(?:\d+\.\s*)?\[(차단|권고)\]", title)
            kind = "" if not level_mark else " bad" if level_mark.group(1) == "차단" else " warn"
            cards[-1][1].extend([f'<div class="item{kind}">', fragment])
            in_item = True
        else:
            (cards[-1][1] if cards else intro).append(fragment)
    if in_item:
        cards[-1][1].append("</div>")

    out, toc = ['<div class="intro">' + "".join(intro) + "</div>"], []
    for n, (title, body) in enumerate(cards):
        content = "".join(body)
        if not title:
            out.append(content)
            continue
        anchor = f"{prefix}-s{n}"
        plain = html.unescape(re.sub(r"<[^>]+>", "", content)).strip()
        attention = title.startswith(ATTENTION) and plain not in ("", "없음", "- 없음")
        css = "card attention" if attention else "card"
        toc.append((anchor, title, attention))
        if title in folds and not attention:
            out.append(f'<details class="{css}" id="{anchor}"><summary><h2>{inline(title)}</h2></summary>'
                       f"{content}</details>")
        else:
            out.append(f'<section class="{css}" id="{anchor}"><h2>{inline(title)}</h2>{content}</section>')
    return "".join(out), toc


def render_diff(source):
    rows = []
    for line in source.split("\n"):
        if line.startswith("diff --git"):
            kind = "file"
        elif line.startswith("@@"):
            kind = "hunk"
        elif line.startswith("+") and not line.startswith("+++"):
            kind = "add"
        elif line.startswith("-") and not line.startswith("---"):
            kind = "del"
        else:
            kind = "same"
        rows.append(f'<span class="{kind}">{html.escape(line) or " "}</span>')
    return '<section class="card"><pre class="diff">' + "".join(rows) + "</pre></section>"


def tab_name(path, seen):
    """.review/의 보고는 "보고"로, docs/ 아래의 문서는 어떤 문서인지 알 수 있게 폴더 이름을 붙인다."""
    if path.parent.name == ".review":
        if path.suffix in (".diff", ".patch"):
            return "바뀐 줄"
        return "리뷰 원문" if path.stem == "review" else "보고"
    in_docs = path.parent.name != "docs" and "docs" in path.parts
    name = path.stem if path.suffix == ".md" else path.name
    return f"{path.parent.name} / {name}" if in_docs or seen.count(path.name) > 1 else name


def build_page(title, paths, badges=(), folds=()):
    tabs, panels, summary = [], [], ""
    names = [p.name for p in paths]
    for n, path in enumerate(paths):
        source = path.read_text(encoding="utf-8", errors="replace")
        # 첫 파일이 .review/의 보고이고 문서가 함께 있으면, 보고는 맨 위의 요약이고 문서는 아래의 탭이다.
        if n == 0 and len(paths) > 1 and path.suffix == ".md" and path.parent.name == ".review":
            body, _ = render_markdown(source, "p0", folds)
            summary = f'<div class="summary">{body}</div>'
            continue
        # 문서는 적힌 그대로 렌더링만 한다.
        body = render_diff(source) if path.suffix in (".diff", ".patch") else (
            f'<article class="doc">{render_plain(source)}</article>')
        tabs.append(f'<button type="button" data-tab="{n}">{html.escape(tab_name(path, names))}</button>')
        panels.append(f'<div class="panel" data-panel="{n}">{body}</div>')

    marks = []
    for badge in badges:
        text, _, kind = badge.rpartition("=")
        if kind not in ("ok", "warn", "bad"):
            text, kind = badge, ""
        marks.append(f'<span class="badge {kind}">{html.escape(text)}</span>')

    values = {
        "TITLE": html.escape(title),
        "BADGES": "".join(marks),
        "SUMMARY": summary,
        "TABS": "".join(tabs) if len(tabs) > 1 else "",
        "PANELS": "\n".join(panels),
    }
    # 한 번에 바꿔서, 문서 안의 {{...}}는 다시 바뀌지 않는다.
    return re.sub(r"\{\{(TITLE|BADGES|SUMMARY|TABS|PANELS)\}\}",
                  lambda m: values[m.group(1)], TEMPLATE.read_text(encoding="utf-8"))


PLAIN_PAGE = """<!doctype html>
<html lang="ko"><head><meta charset="utf-8"><title>원문</title>
<style>
:root { color-scheme: light dark; --bg: #f6f7f9; --ink: #232936; --dim: #646d7e; --line: #e1e4ea; --soft: #eceef3; }
@media (prefers-color-scheme: dark) { :root { --bg: #0e1016; --ink: #e6e8ef; --dim: #98a0b3; --line: #2a2f3d; --soft: #1e222d; } }
body { margin: 0; background: var(--bg); color: var(--ink);
  font: 13px/1.6 -apple-system, BlinkMacSystemFont, "Pretendard", "Apple SD Gothic Neo", "Segoe UI", sans-serif; }
article { max-width: 760px; margin: 0 auto; padding: 16px 18px 60px; overflow-wrap: anywhere; }
h1 { font-size: 18px; } h2 { font-size: 15px; border-bottom: 1px solid var(--line); padding-bottom: 4px; margin-top: 22px; } h3 { font-size: 13.5px; margin-top: 16px; }
p { margin: 5px 0; } ul, ol { padding-left: 20px; margin: 5px 0; }
code { font: .9em ui-monospace, "SF Mono", Menlo, monospace; background: var(--soft); border-radius: 4px; padding: 1px 4px; }
pre { background: var(--soft); border-radius: 6px; padding: 8px 12px; overflow-x: auto; } pre code { padding: 0; }
.table { overflow-x: auto; } table { border-collapse: collapse; } .short-first td:first-child { white-space: nowrap; } th, td { border: 1px solid var(--line); padding: 4px 10px; text-align: left; vertical-align: top; }
blockquote { margin: 6px 0; padding-left: 12px; border-left: 3px solid var(--line); color: var(--dim); }
</style></head><body><article>{{BODY}}</article></body></html>
"""


def build_plain_page(paths):
    """꾸미지 않은 마크다운 미리보기. 카드, 항목 상자, 두 칸 배치를 만들지 않는다."""
    bodies = [render_plain(p.read_text(encoding="utf-8", errors="replace")) for p in paths]
    return PLAIN_PAGE.replace("{{BODY}}", "<hr>".join(bodies))


def main(argv=None):
    parser = argparse.ArgumentParser(description="마크다운 보고와 문서를 HTML로 연다.")
    parser.add_argument("files", nargs="+", type=Path)
    parser.add_argument("--title", default="")
    parser.add_argument("--plain", action="store_true", help="꾸미지 않은 마크다운 미리보기로 보여 준다")
    parser.add_argument("--out", type=Path, default=Path(".review/report.html"))
    parser.add_argument("--badge", action="append", default=[])
    parser.add_argument("--fold", action="append", default=[])
    parser.add_argument("--no-open", action="store_true")
    args = parser.parse_args(argv)

    missing = [str(p) for p in args.files if not p.is_file()]
    if missing:
        print("파일이 없습니다: " + ", ".join(missing), file=sys.stderr)
        return 1
    if args.out.resolve() in {p.resolve() for p in args.files}:
        print("출력 파일이 입력 파일과 같습니다.", file=sys.stderr)
        return 1

    args.out.parent.mkdir(parents=True, exist_ok=True)
    if not args.plain and not args.title:
        print("--title이 필요합니다.", file=sys.stderr)
        return 1
    page = build_plain_page(args.files) if args.plain else build_page(args.title, args.files, args.badge, args.fold)
    args.out.write_text(page, encoding="utf-8")
    out = args.out.resolve()
    print(out)

    if not args.no_open and not webbrowser.open(out.as_uri()):
        print("브라우저를 열지 못했습니다.", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
