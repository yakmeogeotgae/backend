package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.yakmeogeotgae.shared.Covers;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * {@code @Covers} 값이 맞는 spec과 도메인 규칙을 가리키는지 검사하는 규칙을 확인한다. 예시 코드는 {@code archfixture.covers} 패키지에, 예시 문서는
 * {@code coversfixture}에 있다.
 */
class CoversRulesTest {

    private static final Path SPEC_DIR = Path.of("src/test/resources/coversfixture/spec");
    private static final Path DOMAIN_DIR = Path.of("src/test/resources/coversfixture/domain");

    @Covers("27:AC-1")
    @ParameterizedTest
    @CsvSource({
        "plain, AC-3",
        "nonnumeric, x:AC-3",
        "shape, 99:AC3"
    })
    void 값이_티켓번호와_AC_번호의_모양이나_규칙_ID의_모양이_아니면_검사가_실패한다(String example, String value) {
        assertRejected(example, value);
    }

    @Covers("27:AC-2")
    @Test
    void 티켓_번호의_spec_파일이_없으면_검사가_실패한다() {
        assertRejected("nospec", "97:AC-1");
    }

    @Covers("27:AC-3")
    @Test
    void spec의_수용_기준_표에_AC_번호가_없으면_검사가_실패한다() {
        assertRejected("noac", "99:AC-9");
    }

    @Covers("27:AC-4")
    @Test
    void 도메인_문서에_없는_규칙_ID이면_검사가_실패한다() {
        assertRejected("norule", "R-SAMPLE-9");
    }

    @Covers("27:AC-5")
    @ParameterizedTest
    @CsvSource({
        "classlevel, 97:AC-1",
        "methodlevel, 99:AC-9"
    })
    void 클래스에_적은_값이나_메서드에_적은_값이_틀리면_검사가_실패한다(String example, String value) {
        assertRejected(example, value);
    }

    @Covers("27:AC-6")
    @Test
    void 값이_모두_맞으면_spec_기준과_규칙_ID와_다른_spec의_기준이_함께_있어도_검사를_통과한다() {
        String root = "archfixture.covers.valid";

        assertThatCode(() -> rule(root).check(classesIn(root))).doesNotThrowAnyException();
    }

    @Covers("27:AC-7")
    @Test
    void Covers가_없는_테스트는_검사하지_않는다() {
        String root = "archfixture.covers.nocovers";

        assertThatCode(() -> rule(root).check(classesIn(root))).doesNotThrowAnyException();
    }

    @Covers("27:AC-8")
    @Test
    void 저장소의_테스트_코드의_Covers는_모두_존재하는_spec의_기준과_도메인_규칙을_가리킨다() {
        JavaClasses tests = new ClassFileImporter()
            .withImportOption(new ImportOption.OnlyIncludeTests())
            .importPackages(ArchitectureTest.ROOT);

        // 가져온 클래스가 비면 규칙이 아무것도 검사하지 않고 통과한다.
        assertThat(tests.contain(CoversRulesTest.class)).isTrue();
        assertThatCode(
            () -> ArchitectureRules
                .coversValuesMatchSpecs(ArchitectureTest.ROOT, Path.of("docs/spec"), Path.of("docs/domain"))
                .check(tests)
        ).doesNotThrowAnyException();
    }

    private static void assertRejected(String example, String value) {
        String root = "archfixture.covers." + example;

        assertThatThrownBy(() -> rule(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("'" + value + "'");
    }

    private static ArchRule rule(String root) {
        return ArchitectureRules.coversValuesMatchSpecs(root, SPEC_DIR, DOMAIN_DIR);
    }

    private static JavaClasses classesIn(String root) {
        return new ClassFileImporter().importPackages(root);
    }

}
