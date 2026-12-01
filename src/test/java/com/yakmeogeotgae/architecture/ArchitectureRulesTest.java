package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 구조 검사의 규칙이 어기는 코드에서 실패하는지 확인한다. 예시 코드는 {@code archfixture} 패키지에 있다. */
class ArchitectureRulesTest {

    @Test
    void 한_방향으로_흐르고_계층을_건너뛰는_코드는_계층_검사를_통과한다() {
        assertThatCode(() -> ArchitectureRules.layers("archfixture.allowed").check(classesIn("archfixture.allowed")))
            .doesNotThrowAnyException();
    }

    @Covers("AC-3")
    @ParameterizedTest
    @ValueSource(strings = {
        "applicationtopresentation",
        "implementtoapplication",
        "infrastructuretoimplement",
        "applicationtoinfrastructure"})
    void 계층의_의존_방향을_어기거나_응용이_인프라를_참조하면_계층_검사가_실패한다(String violation) {
        String root = "archfixture.layer." + violation;

        assertThatThrownBy(() -> ArchitectureRules.layers(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"presentation", "application", "implement", "infrastructure"})
    void 도메인_계층이_다른_계층을_참조하면_도메인_검사가_실패한다(String layer) {
        String root = "archfixture.domainto" + layer;

        assertThatThrownBy(() -> ArchitectureRules.domainDependsOnNoLayer(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"samedomain", "otherdomain", "fromdto"})
    void 응용_계층의_클래스가_다른_응용_계층의_클래스를_부르면_호출_검사가_실패한다(String violation) {
        String root = "archfixture.appcall." + violation;

        assertThatThrownBy(() -> ArchitectureRules.applicationCallsNoApplication(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Test
    void 응용_계층이_입력_DTO를_쓰고_입력_DTO를_조합해도_호출_검사를_통과한다() {
        assertThatCode(
            () -> ArchitectureRules.applicationCallsNoApplication("archfixture.allowed")
                .check(classesIn("archfixture.allowed"))
        ).doesNotThrowAnyException();
    }

    @Covers("AC-3")
    @Test
    void 도메인_사이에_순환이_있으면_순환_검사가_실패한다() {
        String root = "archfixture.cycle.domains";

        assertThatThrownBy(() -> ArchitectureRules.noCyclesBetweenDomains(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Cycle detected");
    }

    @Covers("AC-3")
    @Test
    void 도메인_안의_패키지_사이에_순환이_있으면_순환_검사가_실패한다() {
        String root = "archfixture.cycle.packages";

        assertThatThrownBy(() -> ArchitectureRules.noCyclesBetweenPackages(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Cycle detected");
    }

    private static JavaClasses classesIn(String root) {
        return new ClassFileImporter().importPackages(root);
    }

}
