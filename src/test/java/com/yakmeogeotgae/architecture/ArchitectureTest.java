package com.yakmeogeotgae.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** 실제 코드의 구조 검사. 규칙이 어기는 코드를 잡는지는 {@link ArchitectureRulesTest}가 확인한다. */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "com.yakmeogeotgae";

    @ArchTest
    static final ArchRule 계층의_의존은_한_방향으로만_흐른다 = ArchitectureRules.layers(ROOT);

    @ArchTest
    static final ArchRule 도메인_계층은_다른_계층을_참조하지_않는다 = ArchitectureRules.domainDependsOnNoLayer(ROOT);

    @ArchTest
    static final ArchRule 응용_계층의_클래스는_다른_응용_계층의_클래스를_부르지_않는다 = ArchitectureRules
        .applicationCallsNoApplication(ROOT);

    @ArchTest
    static final ArchRule 도메인_사이에_순환이_없다 = ArchitectureRules.noCyclesBetweenDomains(ROOT);

    @ArchTest
    static final ArchRule 도메인_안의_패키지_사이에_순환이_없다 = ArchitectureRules.noCyclesBetweenPackages(ROOT);

}
