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

/** 코드 모양 규칙(엔티티, 값 객체, 컨트롤러, DTO, Reader)이 어기는 코드에서 실패하는지 확인한다. 예시 코드는 {@code archfixture} 패키지에 있다. */
class CodeShapeRulesTest {

    @Covers("24:AC-1")
    @Test
    void 엔티티에_매개변수_있는_생성자가_있으면_엔티티_생성자_검사가_실패한다() {
        String root = "archfixture.entityctor.parameterized";

        assertThatThrownBy(() -> ArchitectureRules.entityHasNoParameterizedConstructor(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("has a constructor with parameters");
    }

    @Covers("24:AC-2")
    @Test
    void 엔티티의_기본_생성자가_protected가_아니면_기본_생성자_검사가_실패한다() {
        String root = "archfixture.entityctor.publicdefault";

        assertThatThrownBy(() -> ArchitectureRules.entityDefaultConstructorIsProtected(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("does not have a protected no-args constructor");
    }

    @Covers("24:AC-3")
    @Test
    void Embeddable_클래스가_record가_아니면_값_객체_검사가_실패한다() {
        String root = "archfixture.embeddable";

        assertThatThrownBy(() -> ArchitectureRules.embeddableIsRecord(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("Violator");
    }

    @Covers("24:AC-4")
    @Test
    void 컨트롤러가_Swagger_어노테이션을_쓰면_컨트롤러_검사가_실패한다() {
        String root = "archfixture.controllerswagger.parameterlevel";

        assertThatThrownBy(() -> ArchitectureRules.controllerUsesNoSwagger(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("OrderController");
    }

    @Covers("24:AC-5")
    @Test
    void 컨트롤러가_짝인_ControllerDocs를_상속하지_않으면_Docs_짝_검사가_실패한다() {
        String root = "archfixture.controllerdocs.wrongdocs";

        assertThatThrownBy(() -> ArchitectureRules.controllerExtendsItsDocs(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("does not extend OrderControllerDocs");
    }

    @Covers("24:AC-6")
    @ParameterizedTest
    @ValueSource(strings = {"name", "parameter"})
    void 컨트롤러의_요청_매핑_메서드가_Docs에_없으면_Docs_메서드_검사가_실패한다(String violation) {
        String root = "archfixture.docsmethod." + violation;

        assertThatThrownBy(() -> ArchitectureRules.controllerMappingMethodsAreInDocs(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("is not declared in");
    }

    @Covers("24:AC-7")
    @Test
    void ControllerDocs에_Tag가_없으면_Docs_Tag_검사가_실패한다() {
        String root = "archfixture.docsannotation.notag";

        assertThatThrownBy(() -> ArchitectureRules.controllerDocsHasTag(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("OrderControllerDocs");
    }

    @Covers("24:AC-7")
    @Test
    void ControllerDocs의_추상_메서드에_Operation이_없으면_Docs_Operation_검사가_실패한다() {
        String root = "archfixture.docsannotation.nooperation";

        assertThatThrownBy(() -> ArchitectureRules.controllerDocsMethodsHaveOperation(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("OrderControllerDocs.create");
    }

    @Covers("24:AC-8")
    @ParameterizedTest
    @CsvSource({"request,quantity", "nested,phone"})
    void DTO_record의_컴포넌트에_Schema가_없으면_Schema_검사가_실패한다(String violation, String field) {
        String root = "archfixture.schema." + violation;

        assertThatThrownBy(() -> ArchitectureRules.dtoRecordComponentsHaveSchema(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("." + field);
    }

    @Covers("24:AC-9")
    @Test
    void Reader의_공개_메서드가_find_exists_count로_시작하지_않으면_Reader_검사가_실패한다() {
        String root = "archfixture.reader";

        assertThatThrownBy(() -> ArchitectureRules.readerMethodsStartWithQueryVerb(root).check(classesIn(root)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("OrderReader.get")
            .hasMessageNotContaining("OrderReader.find")
            .hasMessageNotContaining("OrderReader.exists")
            .hasMessageNotContaining("OrderReader.count");
    }

    @Covers("24:AC-10")
    @Test
    void 엔티티와_값_객체와_컨트롤러와_DTO와_Reader가_규칙을_지키면_코드_모양_검사를_모두_통과한다() {
        String root = "archfixture.allowed";
        JavaClasses classes = classesIn(root);

        assertThatCode(() -> {
            ArchitectureRules.entityHasNoParameterizedConstructor(root).check(classes);
            ArchitectureRules.entityDefaultConstructorIsProtected(root).check(classes);
            ArchitectureRules.embeddableIsRecord(root).check(classes);
            ArchitectureRules.controllerUsesNoSwagger(root).check(classes);
            ArchitectureRules.controllerExtendsItsDocs(root).check(classes);
            ArchitectureRules.controllerMappingMethodsAreInDocs(root).check(classes);
            ArchitectureRules.controllerDocsHasTag(root).check(classes);
            ArchitectureRules.controllerDocsMethodsHaveOperation(root).check(classes);
            ArchitectureRules.dtoRecordComponentsHaveSchema(root).check(classes);
            ArchitectureRules.readerMethodsStartWithQueryVerb(root).check(classes);
        }).doesNotThrowAnyException();
    }

    private static JavaClasses classesIn(String root) {
        return new ClassFileImporter().importPackages(root);
    }

}
