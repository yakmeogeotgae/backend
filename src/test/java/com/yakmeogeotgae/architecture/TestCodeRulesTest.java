package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 테스트 코드의 구조 검사가 어기는 코드에서 실패하는지 확인한다. 예시 코드는 {@code archfixture.testcode} 패키지에 있다. */
class TestCodeRulesTest {

    @Covers("83:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {
        "disabledclass",
        "disabledmethod",
        "disabledif",
        "enabledif",
        "disabledon",
        "enabledon",
        "springdisabledif",
        "assumptions",
        "assertjassumptions"})
    void 테스트_코드가_테스트를_끄는_표시를_쓰면_비활성화_검사가_실패한다(String violation) {
        String root = "archfixture.testcode." + violation;

        assertThatThrownBy(() -> TestCodeRules.noDisabledTests(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("83:AC-2")
    @ParameterizedTest
    @ValueSource(strings = {"threadsleep", "timeunitsleep"})
    void 테스트_코드가_sleep으로_기다리면_sleep_검사가_실패한다(String violation) {
        String root = "archfixture.testcode." + violation;

        assertThatThrownBy(() -> TestCodeRules.noSleep(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("83:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"transactionalclass", "jakartatransactional", "datajpatest"})
    void 테스트_클래스가_롤백되는_트랜잭션을_선언하면_클래스의_롤백_검사가_실패한다(String violation) {
        String root = "archfixture.testcode." + violation;

        assertThatThrownBy(() -> TestCodeRules.noTransactionalTestClasses(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("83:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"transactionalmethod", "transactionalparameterized"})
    void 테스트_메서드가_롤백되는_트랜잭션을_선언하면_메서드의_롤백_검사가_실패한다(String violation) {
        String root = "archfixture.testcode." + violation;

        assertThatThrownBy(() -> TestCodeRules.noTransactionalTestMethods(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    private static JavaClasses classesIn(String root) {
        return new ClassFileImporter().importPackages(root);
    }

}
