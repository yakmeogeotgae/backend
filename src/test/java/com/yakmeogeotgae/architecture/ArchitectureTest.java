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
    static final ArchRule 외부_연동_계층은_구현_계층의_인터페이스와_record만_참조한다 = ArchitectureRules
        .externalUsesImplementInterfacesAndRecordsOnly(ROOT);

    @ArchTest
    static final ArchRule 도메인_계층은_다른_계층을_참조하지_않는다 = ArchitectureRules.domainDependsOnNoLayer(ROOT);

    @ArchTest
    static final ArchRule 도메인_객체는_현재_시각을_직접_읽지_않는다 = ArchitectureRules.domainReadsNoCurrentTime(ROOT);

    @ArchTest
    static final ArchRule 응용_계층의_클래스는_다른_응용_계층의_클래스를_부르지_않는다 = ArchitectureRules
        .applicationCallsNoApplication(ROOT);

    @ArchTest
    static final ArchRule 응용_계층은_TransactionTemplate을_쓰지_않는다 = ArchitectureRules
        .applicationUsesNoTransactionTemplate(ROOT);

    @ArchTest
    static final ArchRule 응용_계층의_클래스_이름은_Command나_UseCase로_끝나지_않는다 = ArchitectureRules
        .applicationNamesHaveNoCommandOrUseCase(ROOT);

    @ArchTest
    static final ArchRule 응용_계층의_DTO는_record다 = ArchitectureRules.applicationDtoIsRecord(ROOT);

    @ArchTest
    static final ArchRule 요청_DTO는_도메인_계층의_enum만_참조한다 = ArchitectureRules.requestDtoDependsOnDomainEnumOnly(ROOT);

    @ArchTest
    static final ArchRule DTO_record는_private_builder를_가진다 = ArchitectureRules.dtoRecordHasPrivateBuilder(ROOT);

    @ArchTest
    static final ArchRule 엔티티는_매개변수_있는_생성자를_두지_않는다 = ArchitectureRules.entityHasNoParameterizedConstructor(ROOT);

    @ArchTest
    static final ArchRule 엔티티의_기본_생성자는_protected다 = ArchitectureRules.entityDefaultConstructorIsProtected(ROOT);

    @ArchTest
    static final ArchRule Embeddable은_record다 = ArchitectureRules.embeddableIsRecord(ROOT);

    @ArchTest
    static final ArchRule 컨트롤러는_Swagger_어노테이션을_쓰지_않는다 = ArchitectureRules.controllerUsesNoSwagger(ROOT);

    @ArchTest
    static final ArchRule 컨트롤러는_짝인_ControllerDocs를_상속한다 = ArchitectureRules.controllerExtendsItsDocs(ROOT);

    @ArchTest
    static final ArchRule 컨트롤러의_요청_매핑_메서드는_ControllerDocs에_있다 = ArchitectureRules
        .controllerMappingMethodsAreInDocs(ROOT);

    @ArchTest
    static final ArchRule ControllerDocs는_Tag를_가진다 = ArchitectureRules.controllerDocsHasTag(ROOT);

    @ArchTest
    static final ArchRule ControllerDocs의_추상_메서드는_Operation을_가진다 = ArchitectureRules
        .controllerDocsMethodsHaveOperation(ROOT);

    @ArchTest
    static final ArchRule DTO_record의_컴포넌트는_Schema를_가진다 = ArchitectureRules.dtoRecordComponentsHaveSchema(ROOT);

    @ArchTest
    static final ArchRule Reader의_공개_메서드는_find_exists_count로_시작한다 = ArchitectureRules
        .readerMethodsStartWithQueryVerb(ROOT);

    @ArchTest
    static final ArchRule 구현_계층의_메서드_이름에는_인프라_용어가_없다 = ArchitectureRules
        .implementMethodNamesHaveNoInfraTerms(ROOT);

    @ArchTest
    static final ArchRule 도메인_사이에_순환이_없다 = ArchitectureRules.noCyclesBetweenDomains(ROOT);

    @ArchTest
    static final ArchRule 도메인_안의_패키지_사이에_순환이_없다 = ArchitectureRules.noCyclesBetweenPackages(ROOT);

}
