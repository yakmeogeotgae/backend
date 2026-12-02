package com.yakmeogeotgae.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * {@code docs/architecture.md}의 의존 방향. 실제 코드와 위반 예시에 같은 규칙을 걸려고 루트 패키지를 인자로 받는다. 아직 클래스가 없는 계층이 있어서 검사할 클래스가 없는 규칙도
 * 통과시킨다.
 */
final class ArchitectureRules {

    private ArchitectureRules() {
    }

    static ArchRule layers(String root) {
        return layeredArchitecture().consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("presentation")
            .definedBy(root + "..presentation..")
            .layer("application")
            .definedBy(root + "..application..")
            .layer("implement")
            .definedBy(root + "..implement..")
            .layer("infrastructure")
            .definedBy(root + "..infrastructure..")
            .whereLayer("presentation")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("application")
            .mayOnlyBeAccessedByLayers("presentation")
            .whereLayer("implement")
            .mayOnlyBeAccessedByLayers("presentation", "application")
            // 응용 계층은 건너뛰기의 예외로 인프라 계층을 참조하지 않는다.
            .whereLayer("infrastructure")
            .mayOnlyBeAccessedByLayers("presentation", "implement");
    }

    static ArchRule domainDependsOnNoLayer(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                root + "..presentation..",
                root + "..application..",
                root + "..implement..",
                root + "..infrastructure.."
            )
            .allowEmptyShould(true);
    }

    static ArchRule applicationCallsNoApplication(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..application..")
            .should(callAnotherApplicationClass(root))
            .allowEmptyShould(true);
    }

    static ArchRule applicationUsesNoTransactionTemplate(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..application..")
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.transaction.support.TransactionTemplate")
            .allowEmptyShould(true);
    }

    static ArchRule applicationNamesHaveNoCommandOrUseCase(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..application..")
            .should()
            .haveSimpleNameEndingWith("Command")
            .orShould()
            .haveSimpleNameEndingWith("UseCase")
            .allowEmptyShould(true);
    }

    /** 중첩 클래스는 뺀다. Lombok의 빌더가 중첩 클래스로 생긴다. */
    static ArchRule applicationDtoIsRecord(String root) {
        return classes().that()
            .resideInAPackage(root + "..application..dto..")
            .and()
            .areTopLevelClasses()
            .should()
            .beRecords()
            .allowEmptyShould(true);
    }

    /** 중첩 클래스는 바깥 클래스의 이름으로 요청 DTO인지 가린다. */
    static ArchRule requestDtoDependsOnNoDomain(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..presentation..")
            .and(requestDto())
            .should()
            .dependOnClassesThat()
            .resideInAPackage(root + "..domain..")
            .allowEmptyShould(true);
    }

    /** 요청 DTO는 뺀다. 빌더를 실제로 쓰는지는 검사하지 못한다. */
    static ArchRule dtoRecordHasPrivateBuilder(String root) {
        return classes().that()
            .areRecords()
            .and()
            .resideInAnyPackage(root + "..application..dto..", root + "..presentation..dto..")
            .and(DescribedPredicate.not(requestDto()))
            .should(havePrivateStaticBuilder())
            .allowEmptyShould(true);
    }

    static ArchRule noCyclesBetweenDomains(String root) {
        return slices().matching(root + ".(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true);
    }

    static ArchRule noCyclesBetweenPackages(String root) {
        return slices().matching(root + ".(*).(*)..")
            .should()
            .beFreeOfCycles()
            .allowEmptyShould(true);
    }

    /** 입력 DTO는 값이라 호출의 대상에서 뺀다. 중첩 클래스는 바깥 클래스와 한 클래스로 본다. */
    private static ArchCondition<JavaClass> callAnotherApplicationClass(String root) {
        DescribedPredicate<JavaClass> application = JavaClass.Predicates.resideInAPackage(root + "..application..");
        DescribedPredicate<JavaClass> dto = JavaClass.Predicates.resideInAPackage(root + "..application..dto..");

        return new ArchCondition<>("call another application class") {

            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getDirectDependenciesFromSelf()
                    .stream()
                    .filter(dependency -> {
                        JavaClass target = dependency.getTargetClass().getBaseComponentType();

                        return application.test(target) && !dto.test(target)
                            && !outermost(target).equals(outermost(origin));
                    })
                    .forEach(
                        dependency -> events
                            .add(SimpleConditionEvent.satisfied(dependency, dependency.getDescription()))
                    );
            }

        };
    }

    private static DescribedPredicate<JavaClass> requestDto() {
        return DescribedPredicate
            .describe("are request DTOs", javaClass -> outermost(javaClass).getSimpleName().endsWith("Request"));
    }

    private static ArchCondition<JavaClass> havePrivateStaticBuilder() {
        return new ArchCondition<>("have a private static builder()") {

            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                boolean found = javaClass.getMethods()
                    .stream()
                    .anyMatch(
                        method -> method.getName().equals("builder")
                            && method.getRawParameterTypes().isEmpty()
                            && method.getModifiers().contains(JavaModifier.STATIC)
                            && method.getModifiers().contains(JavaModifier.PRIVATE)
                    );

                if (!found) {
                    events.add(
                        SimpleConditionEvent.violated(
                            javaClass,
                            javaClass.getName() + " does not have a private static builder()"
                        )
                    );
                }
            }

        };
    }

    private static JavaClass outermost(JavaClass javaClass) {
        return javaClass.getEnclosingClass()
            .map(ArchitectureRules::outermost)
            .orElse(javaClass);
    }

}
