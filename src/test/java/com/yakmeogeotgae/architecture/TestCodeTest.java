package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** 실제 테스트 코드의 구조 검사. 규칙이 어기는 코드를 잡는지는 {@link TestCodeRulesTest}가 확인한다. */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.OnlyIncludeTests.class)
class TestCodeTest {

    /** 가져온 클래스가 비면 아래의 규칙은 아무것도 검사하지 않고 통과한다. */
    @ArchTest
    static void 실제_테스트_클래스를_읽는다(JavaClasses tests) {
        assertThat(tests.contain(TestCodeTest.class)).isTrue();
    }

    @ArchTest
    static final ArchRule 테스트를_끄는_표시를_쓰지_않는다 = TestCodeRules.noDisabledTests(ArchitectureTest.ROOT);

    @ArchTest
    static final ArchRule sleep으로_시간을_기다리지_않는다 = TestCodeRules.noSleep(ArchitectureTest.ROOT);

    @ArchTest
    static final ArchRule 테스트_클래스는_롤백되는_트랜잭션을_선언하지_않는다 = TestCodeRules
        .noTransactionalTestClasses(ArchitectureTest.ROOT);

    @ArchTest
    static final ArchRule 테스트_메서드는_롤백되는_트랜잭션을_선언하지_않는다 = TestCodeRules
        .noTransactionalTestMethods(ArchitectureTest.ROOT);

}
