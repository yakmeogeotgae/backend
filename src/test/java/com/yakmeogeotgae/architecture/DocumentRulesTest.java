package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 문서 검사의 규칙이 어긋난 문서를 찾는지 임시 폴더의 예시 문서로 확인한다. */
class DocumentRulesTest {

    @TempDir
    private Path root;

    @Covers("39:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {
        "docs/missing.md",
        ".claude/missing.md",
        ".github/missing.yml",
        "src/missing/Member.java",
        "config/missing.xml"})
    void 문서가_없는_경로를_가리키면_문서와_줄과_경로를_알린다(String path) {
        write("AGENTS.md", "# 안내\n`" + path + "`를 읽는다.\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains("AGENTS.md:2", path);
    }

    @Covers("39:AC-1")
    @Test
    void ADR이_아닌_문서는_상태가_대체됨이어도_검사한다() {
        write(".claude/skills/sample/SKILL.md", "- 상태: 대체됨 (ADR-0001)\n`docs/missing.md`\n");
        write("docs/adr/0001-sample.md", "# ADR-0001\n- 상태: 승인\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains(".claude/skills/sample/SKILL.md:2", "docs/missing.md");
    }

    @Covers("39:AC-2")
    @ParameterizedTest
    @ValueSource(strings = {
        "docs/spec/{number}.md",
        "docs/<name>.md",
        "docs/*.md",
        "src/…/Member.java",
        "docs/a b.md",
        "docs/spec/번호.md",
        "docs/journal/YYYY-MM-DD.md",
        "docs/api/",
        ".claude/worktrees/",
        "docs/prepare"})
    void 자리_표시가_있는_경로와_정한_예외_경로는_없어도_통과한다(String path) {
        write("AGENTS.md", "`" + path + "`\n");

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-2")
    @Test
    void 있는_경로는_뒤에_줄_번호가_붙어도_통과한다() {
        write("docs/guide/flow.md", "# 흐름\n");
        write("AGENTS.md", "`docs/guide/flow.md` `docs/guide/flow.md:1` `docs/guide/flow.md:1-3` `docs/guide/`\n");

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-3")
    @Test
    void 링크가_가리키는_문서가_없으면_검사가_실패한다() {
        write(".claude/skills/work/SKILL.md", "[개발](references/develop.md)\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains(".claude/skills/work/SKILL.md:1", "references/develop.md");
    }

    @Covers("39:AC-3")
    @Test
    void 링크가_문서를_둔_폴더의_상대_경로로_있는_문서를_가리키면_통과한다() {
        write(".claude/skills/work/references/develop.md", "# 개발\n");
        write(".claude/skills/work/SKILL.md", "[개발](references/develop.md) [밖](https://example.com/a.md)\n");

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-4")
    @Test
    void 가리킨_문서에_그_이름의_절이_없으면_검사가_실패한다() {
        write(".claude/rules/conventions.md", "# 컨벤션\n## 이름\n");
        write("AGENTS.md", "`.claude/rules/conventions.md`의 \"검증\"을 따른다.\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains("AGENTS.md:1", ".claude/rules/conventions.md", "검증");
    }

    @Covers("39:AC-4")
    @ParameterizedTest
    @ValueSource(strings = {"## 검증", "### 검증 (ADR-0001)", "- 검증: 자동"})
    void 제목이나_괄호가_붙은_제목이나_항목의_이름이_있으면_통과한다(String section) {
        write("docs/adr/0001-sample.md", "# ADR-0001\n- 상태: 승인\n");
        write(".claude/rules/conventions.md", "# 컨벤션\n" + section + "\n");
        write("AGENTS.md", "`.claude/rules/conventions.md`의 \"검증\"을 따른다.\n");

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-5")
    @Test
    void 도메인_문서의_표에_없는_규칙_번호를_적으면_검사가_실패한다() {
        write("docs/domain/sample.md", "- 상태: 승인\n| R-SAMPLE-1 | 있는 규칙 |\n");
        write("AGENTS.md", "R-SAMPLE-1은 있고 R-SAMPLE-9는 없다.\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains("AGENTS.md:1", "R-SAMPLE-9");
    }

    @Covers("39:AC-6")
    @Test
    void 없는_ADR_번호를_적으면_검사가_실패한다() {
        write("docs/adr/0001-sample.md", "# ADR-0001\n- 상태: 승인\n");
        write("AGENTS.md", "ADR-0001은 있고 ADR-0099는 없다.\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains("AGENTS.md:1", "ADR-0099");
    }

    @Covers("39:AC-7")
    @Test
    void ADR_폴더_밖의_문서가_대체된_ADR을_적으면_검사가_실패한다() {
        writeReplacedAdr();
        write("docs/architecture.md", "- 상태: 승인\n인증은 ADR-0001을 따른다.\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains("docs/architecture.md:2", "ADR-0001");
    }

    @Covers("39:AC-7")
    @Test
    void ADR_폴더_안에서는_대체된_ADR을_적어도_통과한다() {
        writeReplacedAdr();

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-8")
    @ParameterizedTest
    @CsvSource({
        "docs/architecture.md, - 상태: 확정",
        "docs/domain/sample.md, - 상태: 대체됨 (ADR-0001)",
        "docs/adr/0002-new.md, - 상태: 대체됨",
        "docs/adr/0002-new.md, - 날짜: 2026-01-01"})
    void 상태가_초안이나_승인이_아니거나_ADR에_상태가_없으면_검사가_실패한다(String path, String statusLine) {
        write("docs/adr/0001-old.md", "# ADR-0001\n- 상태: 승인\n");
        write(path, "# 문서\n" + statusLine + "\n");

        assertThat(violations()).singleElement()
            .asString()
            .contains(path, "상태");
    }

    @Covers("39:AC-8")
    @ParameterizedTest
    @ValueSource(strings = {"초안", "승인"})
    void 상태가_초안이나_승인이면_통과한다(String status) {
        write("docs/architecture.md", "- 상태: " + status + "\n");
        write("docs/domain/sample.md", "- 상태: " + status + "\n");
        write("docs/adr/0001-sample.md", "- 상태: " + status + "\n");

        assertThat(violations()).isEmpty();
    }

    @Covers("39:AC-9")
    @ParameterizedTest
    @CsvSource({
        "승인, 승인, - 대체: ADR-0001",
        "대체됨 (ADR-0003), 승인, - 대체: ADR-0001",
        "대체됨 (ADR-0002), 승인, - 날짜: 2026-01-01"})
    void 승인한_ADR의_대체와_대체된_ADR의_상태가_서로_맞지_않으면_검사가_실패한다(
        String oldStatus,
        String newStatus,
        String replacesLine
    ) {
        write("docs/adr/0001-old.md", "# 앞\n- 상태: " + oldStatus + "\n");
        write("docs/adr/0002-new.md", "# 뒤\n- 상태: " + newStatus + "\n" + replacesLine + "\n");
        write("docs/adr/0003-other.md", "# 다른 것\n- 상태: 초안\n- 대체: ADR-0001\n");

        assertThat(violations()).isNotEmpty()
            .allMatch(violation -> violation.contains("대체"));
    }

    @Covers("39:AC-9")
    @Test
    void 아직_초안인_ADR이_대체한다고_적은_ADR은_승인_상태여도_통과한다() {
        write("docs/adr/0001-old.md", "# 앞\n- 상태: 승인\n");
        write("docs/adr/0002-new.md", "# 뒤\n- 상태: 초안\n- 대체: ADR-0001\n");

        assertThat(violations()).isEmpty();
    }

    @Covers({"39:AC-10", "57:AC-6"})
    @ParameterizedTest
    @ValueSource(strings = {
        "docs/spec/1-sample.md",
        "docs/plan/1-sample.md",
        "docs/journal/2026-01-01.md",
        "docs/troubleshooting/sample.md",
        "docs/adr/0001-old.md",
        ".claude/worktrees/copy/AGENTS.md"})
    void 검사에서_빼는_문서의_어긋남은_통과한다(String path) {
        writeReplacedAdr();
        write(path, "# 기록\n- 상태: 대체됨 (ADR-0002)\n`docs/missing.md` ADR-0099 ADR-0001\n");

        assertThat(violations()).isEmpty();
    }

    /** 새 ADR-0002가 ADR-0001을 대체한 모양이다. */
    private void writeReplacedAdr() {
        write("docs/adr/0001-old.md", "# ADR-0001\n- 상태: 대체됨 (ADR-0002)\n");
        write("docs/adr/0002-new.md", "# ADR-0002\n- 상태: 승인\n- 대체: ADR-0001\n\nADR-0001은 느렸다.\n");
    }

    private List<String> violations() {
        return DocumentRules.violations(root);
    }

    private void write(String path, String content) {
        try {
            Path file = root.resolve(path);
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

}
