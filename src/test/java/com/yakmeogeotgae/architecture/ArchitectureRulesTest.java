package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 구조 검사의 규칙이 어기는 코드에서 실패하는지 확인한다. 예시 코드는 {@code archfixture} 패키지에 있다. */
class ArchitectureRulesTest {

    @Test
    void 한_방향으로_흐르고_계층을_건너뛰는_코드는_계층_검사를_통과한다() {
        assertThatCode(() -> ArchitectureRules.layers("archfixture.allowed").check(classesIn("archfixture.allowed")))
            .doesNotThrowAnyException();
    }

    @Covers("19:AC-15")
    @Test
    void 외부_연동_계층이_구현_계층의_인터페이스를_구현하고_도메인을_참조하면_계층_검사를_통과한다() {
        String root = "archfixture.externalport";
        JavaClasses classes = classesIn(root);

        assertThatCode(() -> {
            ArchitectureRules.layers(root).check(classes);
            ArchitectureRules.externalUsesImplementInterfacesAndRecordsOnly(root).check(classes);
        }).doesNotThrowAnyException();
    }

    @Covers("68:AC-11")
    @Test
    void 외부_연동_계층이_구현_계층의_인터페이스가_주고받는_record를_참조하면_외부_연동_검사를_통과한다() {
        String root = "archfixture.externalrecord";
        JavaClasses classes = classesIn(root);

        assertThatCode(() -> {
            ArchitectureRules.layers(root).check(classes);
            ArchitectureRules.externalUsesImplementInterfacesAndRecordsOnly(root).check(classes);
        }).doesNotThrowAnyException();
    }

    @Covers({"19:AC-16", "68:AC-11"})
    @Test
    void 외부_연동_계층이_구현_계층의_인터페이스와_record가_아닌_클래스를_참조하면_외부_연동_검사가_실패한다() {
        String root = "archfixture.layer.externaltoimplementclass";

        assertThatThrownBy(
            () -> ArchitectureRules.externalUsesImplementInterfacesAndRecordsOnly(root).check(classesIn(root))
        )
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers({"19:AC-16", "19:AC-17"})
    @ParameterizedTest
    @ValueSource(strings = {
        "externaltopresentation",
        "externaltoapplication",
        "externaltoinfrastructure",
        "presentationtoexternal",
        "applicationtoexternal",
        "implementtoexternal",
        "infrastructuretoexternal"})
    void 외부_연동_계층이_다른_계층을_참조하거나_다른_계층이_외부_연동_계층을_참조하면_계층_검사가_실패한다(String violation) {
        String root = "archfixture.layer." + violation;

        assertThatThrownBy(() -> ArchitectureRules.layers(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers({"9:AC-3", "19:AC-18"})
    @ParameterizedTest
    @ValueSource(strings = {
        "applicationtopresentation",
        "implementtoapplication",
        "infrastructuretoimplement",
        "infrastructuretoimplementinterface",
        "applicationtoinfrastructure"})
    void 계층의_의존_방향을_어기거나_응용이_인프라를_참조하면_계층_검사가_실패한다(String violation) {
        String root = "archfixture.layer." + violation;

        assertThatThrownBy(() -> ArchitectureRules.layers(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers({"9:AC-3", "19:AC-17"})
    @ParameterizedTest
    @ValueSource(strings = {"presentation", "application", "implement", "infrastructure", "external"})
    void 도메인_계층이_다른_계층을_참조하면_도메인_검사가_실패한다(String layer) {
        String root = "archfixture.domainto" + layer;

        assertThatThrownBy(() -> ArchitectureRules.domainDependsOnNoLayer(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("9:AC-3")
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

    @Covers("9:AC-3")
    @Test
    void 도메인_사이에_순환이_있으면_순환_검사가_실패한다() {
        String root = "archfixture.cycle.domains";

        assertThatThrownBy(() -> ArchitectureRules.noCyclesBetweenDomains(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Cycle detected");
    }

    @Covers("9:AC-3")
    @Test
    void 도메인_안의_패키지_사이에_순환이_있으면_순환_검사가_실패한다() {
        String root = "archfixture.cycle.packages";

        assertThatThrownBy(() -> ArchitectureRules.noCyclesBetweenPackages(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Cycle detected");
    }

    @Covers("22:AC-1")
    @Test
    void 응용_계층의_클래스가_TransactionTemplate을_참조하면_트랜잭션_검사가_실패한다() {
        String root = "archfixture.txtemplate";

        assertThatThrownBy(() -> ArchitectureRules.applicationUsesNoTransactionTemplate(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("22:AC-2")
    @ParameterizedTest
    @CsvSource({"command,NewOrderCommand", "usecase,OrderUseCase"})
    void 응용_계층의_클래스_이름이_Command나_UseCase로_끝나면_이름_검사가_실패한다(String violation, String className) {
        String root = "archfixture.naming." + violation;

        assertThatThrownBy(() -> ArchitectureRules.applicationNamesHaveNoCommandOrUseCase(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining(className);
    }

    @Covers("22:AC-3")
    @Test
    void 응용_계층의_dto_패키지에_record가_아닌_클래스가_있으면_DTO_검사가_실패한다() {
        String root = "archfixture.dtorecord";

        assertThatThrownBy(() -> ArchitectureRules.applicationDtoIsRecord(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers({"22:AC-4", "19:AC-14"})
    @ParameterizedTest
    @ValueSource(strings = {"requestdomain", "requestdomainnested"})
    void 요청_DTO가_도메인_계층의_enum이_아닌_클래스를_참조하면_요청_DTO_검사가_실패한다(String violation) {
        String root = "archfixture." + violation;

        assertThatThrownBy(() -> ArchitectureRules.requestDtoDependsOnDomainEnumOnly(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("OrderCreateRequest");
    }

    @Covers("19:AC-13")
    @Test
    void 요청_DTO가_도메인_계층의_enum을_참조하면_요청_DTO_검사를_통과한다() {
        String root = "archfixture.requestdomainenum";

        assertThatCode(() -> ArchitectureRules.requestDtoDependsOnDomainEnumOnly(root).check(classesIn(root)))
            .doesNotThrowAnyException();
    }

    @Covers("22:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {"missing", "publicbuilder", "nested", "instancebuilder"})
    void DTO_record에_private_builder가_없으면_빌더_검사가_실패한다(String violation) {
        String root = "archfixture.builder." + violation;

        assertThatThrownBy(() -> ArchitectureRules.dtoRecordHasPrivateBuilder(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("private static builder()");
    }

    @Covers("22:AC-6")
    @Test
    void 컨벤션을_지키는_코드는_컨벤션_검사를_모두_통과한다() {
        String root = "archfixture.allowed";
        JavaClasses classes = classesIn(root);

        assertThatCode(() -> {
            ArchitectureRules.applicationUsesNoTransactionTemplate(root).check(classes);
            ArchitectureRules.applicationNamesHaveNoCommandOrUseCase(root).check(classes);
            ArchitectureRules.applicationDtoIsRecord(root).check(classes);
            ArchitectureRules.requestDtoDependsOnDomainEnumOnly(root).check(classes);
            ArchitectureRules.dtoRecordHasPrivateBuilder(root).check(classes);
        }).doesNotThrowAnyException();
    }

    @Covers("83:AC-4")
    @ParameterizedTest
    @CsvSource({
        "localdatetime,Violator",
        "localdate,Violator",
        "instant,Violator",
        "clock,Violator",
        "methodreference,Violator",
        "currenttimemillis,Violator",
        "newdate,Violator",
        "baseentity,BaseEntity"})
    void 도메인_객체가_현재_시각을_직접_읽으면_현재_시각_검사가_실패한다(String violation, String className) {
        String root = "archfixture.domainnow." + violation;

        assertThatThrownBy(() -> ArchitectureRules.domainReadsNoCurrentTime(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining(className);
    }

    @Covers("83:AC-6")
    @ParameterizedTest
    @ValueSource(strings = {"forupdate", "withlock", "fetchjoin", "startforupdate", "startwithlock", "startfetchjoin"})
    void 구현_계층의_메서드_이름에_인프라_용어가_있으면_이름_검사가_실패한다(String violation) {
        String root = "archfixture.implementname." + violation;

        assertThatThrownBy(() -> ArchitectureRules.implementMethodNamesHaveNoInfraTerms(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("83:AC-7")
    @Test
    void 구현_계층이_이름에_인프라_용어가_든_저장소_메서드를_불러도_이름_검사를_통과한다() {
        String root = "archfixture.implementname.repositorycall";

        assertThatCode(() -> ArchitectureRules.implementMethodNamesHaveNoInfraTerms(root).check(classesIn(root)))
            .doesNotThrowAnyException();
    }

    private static JavaClasses classesIn(String root) {
        return new ClassFileImporter().importPackages(root);
    }

}
