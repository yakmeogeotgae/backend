package com.yakmeogeotgae.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.PackageMatcher;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.ElementCollection;
import java.util.Optional;
import java.util.function.BiPredicate;

@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "com.yakmeogeotgae";

    @ArchTest
    static final ArchRule 계층의_의존은_한_방향으로만_흐른다 = layeredArchitecture().consideringOnlyDependenciesInLayers()
        .layer("presentation")
        .definedBy(ROOT + "..presentation..")
        .layer("application")
        .definedBy(ROOT + "..application..")
        .layer("implement")
        .definedBy(ROOT + "..implement..")
        .layer("infrastructure")
        .definedBy(ROOT + "..infrastructure..")
        .layer("external")
        .definedBy(ROOT + "..external..")
        .whereLayer("presentation")
        .mayNotBeAccessedByAnyLayer()
        .whereLayer("application")
        .mayOnlyBeAccessedByLayers("presentation")
        // 외부 연동 계층이 구현 계층의 인터페이스만 참조하는지는 아래의 규칙이 본다.
        .whereLayer("implement")
        .mayOnlyBeAccessedByLayers("presentation", "application", "external")
        // 표현 계층은 인프라 계층을 참조할 수 있지만 응용 계층은 참조하지 않는다.
        .whereLayer("infrastructure")
        .mayOnlyBeAccessedByLayers("presentation", "implement")
        // 외부 연동 계층은 Spring이 연결한다.
        .whereLayer("external")
        .mayNotBeAccessedByAnyLayer();

    @ArchTest
    static final ArchRule 외부_연동_계층은_구현_계층의_인터페이스만_참조한다 = noClasses().that()
        .resideInAPackage(ROOT + "..external..")
        .should()
        .dependOnClassesThat(
            JavaClass.Predicates.resideInAPackage(ROOT + "..implement..")
                .and(DescribedPredicate.not(JavaClass.Predicates.INTERFACES))
        );

    @ArchTest
    static final ArchRule 도메인_계층은_다른_계층을_참조하지_않는다 = noClasses().that()
        .resideInAPackage(ROOT + "..domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            ROOT + "..presentation..",
            ROOT + "..application..",
            ROOT + "..implement..",
            ROOT + "..infrastructure..",
            ROOT + "..external.."
        );

    /** 값의 목록은 ID를 가진 엔티티로 둔다. */
    @ArchTest
    static final ArchRule 도메인_계층에_ElementCollection이_없다 = noFields().that()
        .areDeclaredInClassesThat()
        .resideInAPackage(ROOT + "..domain..")
        .should()
        .beAnnotatedWith(ElementCollection.class);

    @ArchTest
    static final ArchRule 도메인_계층과_인프라_계층은_DTO를_참조하지_않는다 = noClasses().that()
        .resideInAnyPackage(ROOT + "..domain..", ROOT + "..infrastructure..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(ROOT + "..dto..");

    @ArchTest
    static final ArchRule 외부_연동_계층은_결과_DTO만_참조한다 = noClasses().that()
        .resideInAPackage(ROOT + "..external..")
        .should()
        .dependOnClassesThat(
            JavaClass.Predicates.resideInAPackage(ROOT + "..dto..")
                .and(JavaClass.Predicates.resideOutsideOfPackage(ROOT + "..dto.result.."))
        );

    @ArchTest
    static final ArchRule DTO는_도메인_계층이_아닌_계층과_shared를_참조하지_않는다 = noClasses().that()
        .resideInAPackage(ROOT + "..dto..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            ROOT + ".shared..",
            ROOT + "..presentation..",
            ROOT + "..application..",
            ROOT + "..implement..",
            ROOT + "..infrastructure..",
            ROOT + "..external.."
        );

    @ArchTest
    static final ArchRule 요청_DTO와_응답_DTO는_표현_계층만_참조한다 = noClasses().that()
        .resideOutsideOfPackages(ROOT + "..presentation..", ROOT + "..dto.request..", ROOT + "..dto.response..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(ROOT + "..dto.request..", ROOT + "..dto.response..");

    @ArchTest
    static final ArchRule 응용_계층의_클래스는_다른_응용_계층의_클래스를_부르지_않는다 = noClasses().that()
        .resideInAPackage(ROOT + "..application..")
        .should(callAnotherApplicationClass());

    /** {@code member}의 참조가 만드는 도메인 사이의 순환은 예외라 {@code member}가 다른 도메인을 참조하는 의존을 뺀다. {@code shared}는 도메인이 아니라 빼지 않는다. */
    @ArchTest
    static final ArchRule 도메인_사이에_순환이_없다 = slices().matching(ROOT + ".(*)..")
        .should()
        .beFreeOfCycles()
        .ignoreDependency(
            JavaClass.Predicates.resideInAPackage(ROOT + ".member.."),
            DescribedPredicate.not(JavaClass.Predicates.resideInAPackage(ROOT + ".shared.."))
        );

    /** {@code member}는 모든 도메인을 참조할 수 있어 참조를 제한하지 않는다. 새 도메인은 여기에 더해야 통과한다. */
    @ArchTest
    static final ArchRule 도메인은_정한_도메인만_참조한다 = layeredArchitecture().consideringOnlyDependenciesInLayers()
        .layer("auth")
        .definedBy(ROOT + ".auth..")
        .layer("member")
        .definedBy(ROOT + ".member..")
        .layer("family")
        .definedBy(ROOT + ".family..")
        .layer("pet")
        .definedBy(ROOT + ".pet..")
        .layer("medication")
        .definedBy(ROOT + ".medication..")
        .layer("notification")
        .definedBy(ROOT + ".notification..")
        .whereLayer("auth")
        .mayNotAccessAnyLayer()
        .whereLayer("family")
        .mayOnlyAccessLayers("member")
        .whereLayer("pet")
        .mayOnlyAccessLayers("family")
        .whereLayer("medication")
        .mayOnlyAccessLayers("family", "pet", "member")
        .whereLayer("notification")
        .mayOnlyAccessLayers("auth", "medication", "family", "member")
        .ensureAllClassesAreContainedInArchitectureIgnoring(ROOT, ROOT + ".shared..");

    /** 쿼리 문자열로만 조인한 다른 도메인의 테이블은 보지 못한다. */
    @ArchTest
    static final ArchRule 다른_도메인을_참조하면_그_도메인의_구현_계층과_도메인_계층과_결과_DTO만_참조한다 = noClasses().that()
        .resideInAPackage(ROOT + "..")
        .should(dependOnInternalsOfAnotherDomain());

    @ArchTest
    static final ArchRule 도메인_안의_패키지_사이에_순환이_없다 = slices().matching(ROOT + ".(*).(*)..")
        .should()
        .beFreeOfCycles();

    /** 중첩 클래스는 바깥 클래스와 한 클래스로 본다. */
    private static ArchCondition<JavaClass> callAnotherApplicationClass() {
        DescribedPredicate<JavaClass> application = JavaClass.Predicates.resideInAPackage(ROOT + "..application..");

        return dependOn(
            "call another application class",
            (origin, target) -> application.test(target) && !outermost(target).equals(outermost(origin))
        );
    }

    private static ArchCondition<JavaClass> dependOnInternalsOfAnotherDomain() {
        DescribedPredicate<JavaClass> open = JavaClass.Predicates.resideInAnyPackage(
            ROOT + ".shared..",
            ROOT + ".*.implement..",
            ROOT + ".*.domain..",
            ROOT + ".*.dto.result.."
        );

        return dependOn("depend on internals of another domain", (origin, target) -> {
            Optional<String> targetDomain = domainOf(target);

            return targetDomain.isPresent() && !targetDomain.equals(domainOf(origin)) && !open.test(target);
        });
    }

    private static ArchCondition<JavaClass> dependOn(String description, BiPredicate<JavaClass, JavaClass> matches) {
        return new ArchCondition<>(description) {

            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getDirectDependenciesFromSelf()
                    .stream()
                    .filter(dependency -> matches.test(origin, dependency.getTargetClass().getBaseComponentType()))
                    .forEach(
                        dependency -> events
                            .add(SimpleConditionEvent.satisfied(dependency, dependency.getDescription()))
                    );
            }

        };
    }

    private static Optional<String> domainOf(JavaClass javaClass) {
        return PackageMatcher.of(ROOT + ".(*)..")
            .match(javaClass.getPackageName())
            .map(result -> result.getGroup(1));
    }

    private static JavaClass outermost(JavaClass javaClass) {
        return javaClass.getEnclosingClass()
            .map(ArchitectureTest::outermost)
            .orElse(javaClass);
    }

}
