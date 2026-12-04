package com.yakmeogeotgae.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.yakmeogeotgae.shared.Covers;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * {@code docs/architecture.md}의 의존 방향. 실제 코드와 위반 예시에 같은 규칙을 걸려고 루트 패키지를 인자로 받는다. 아직 클래스가 없는 계층이 있어서 검사할 클래스가 없는 규칙도
 * 통과시킨다.
 */
final class ArchitectureRules {

    private static final String INFRA_TERM_NAME = ".*(ForUpdate|WithLock|FetchJoin).*|(forUpdate|withLock|fetchJoin).*";
    private static final List<String> QUERY_VERBS = List.of("find", "exists", "count");
    private static final Pattern COVERS_CRITERION = Pattern.compile("(\\d+):(AC-\\d+)");
    private static final Pattern COVERS_RULE = Pattern.compile("R-[A-Z]+-\\d+");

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
            .layer("external")
            .definedBy(root + "..external..")
            .whereLayer("presentation")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("application")
            .mayOnlyBeAccessedByLayers("presentation")
            // 외부 연동 계층은 구현 계층의 인터페이스를 구현한다(ADR-0010). 인터페이스와 record만인지는 externalUsesImplementInterfacesAndRecordsOnly가
            // 본다.
            .whereLayer("implement")
            .mayOnlyBeAccessedByLayers("presentation", "application", "external")
            // 응용 계층은 건너뛰기의 예외로 인프라 계층을 참조하지 않는다.
            .whereLayer("infrastructure")
            .mayOnlyBeAccessedByLayers("presentation", "implement")
            // 외부 연동 계층은 Spring이 연결한다.
            .whereLayer("external")
            .mayNotBeAccessedByAnyLayer();
    }

    static ArchRule externalUsesImplementInterfacesAndRecordsOnly(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..external..")
            .should()
            .dependOnClassesThat(
                JavaClass.Predicates.resideInAPackage(root + "..implement..")
                    .and(DescribedPredicate.not(JavaClass.Predicates.INTERFACES))
                    .and(DescribedPredicate.not(DescribedPredicate.describe("records", JavaClass::isRecord)))
            )
            .allowEmptyShould(true);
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
                root + "..infrastructure..",
                root + "..external.."
            )
            .allowEmptyShould(true);
    }

    /** 도메인 객체는 현재 시각을 인자로 받는다. 도메인 객체는 도메인 계층의 클래스와 모든 엔티티가 상속하는 {@code BaseEntity}다. */
    static ArchRule domainReadsNoCurrentTime(String root) {
        return noClasses().that(
            JavaClass.Predicates.resideInAPackage(root + "..domain..")
                .or(
                    DescribedPredicate
                        .describe("BaseEntity", c -> c.getName().equals(root + ".shared.entity.BaseEntity"))
                )
        )
            .should()
            .accessTargetWhere(readsCurrentTime())
            .allowEmptyShould(true);
    }

    private static DescribedPredicate<JavaAccess<?>> readsCurrentTime() {
        return DescribedPredicate.describe("reads the current time", access -> {
            JavaClass owner = access.getTargetOwner();

            if (owner.getPackageName().startsWith("java.time")) {
                return access.getName().equals("now");
            }
            if (owner.isEquivalentTo(System.class)) {
                return access.getName().equals("currentTimeMillis");
            }

            return owner.isEquivalentTo(Date.class) && access instanceof JavaConstructorCall call
                && call.getTarget().getRawParameterTypes().isEmpty();
        });
    }

    /** 구현 계층의 메서드 이름은 업무의 말로 짓는다. 인프라 계층의 메서드를 부르는 것은 대상이 아니다. */
    static ArchRule implementMethodNamesHaveNoInfraTerms(String root) {
        return noMethods().that()
            .areDeclaredInClassesThat()
            .resideInAPackage(root + "..implement..")
            .should()
            .haveNameMatching(INFRA_TERM_NAME)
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

    /** 요청 DTO는 값 객체를 만들지 않는다. enum은 만들지 않고 상수를 고르므로 허용한다. 중첩 클래스는 바깥 클래스의 이름으로 요청 DTO인지 가린다. */
    static ArchRule requestDtoDependsOnDomainEnumOnly(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..presentation..")
            .and(requestDto())
            .should()
            .dependOnClassesThat(
                JavaClass.Predicates.resideInAPackage(root + "..domain..")
                    .and(DescribedPredicate.not(JavaClass.Predicates.ENUMS))
            )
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

    static ArchRule entityHasNoParameterizedConstructor(String root) {
        return classes().that()
            .resideInAPackage(root + "..")
            .and()
            .areAnnotatedWith(Entity.class)
            .should(haveNoConstructorWithParameters())
            .allowEmptyShould(true);
    }

    static ArchRule entityDefaultConstructorIsProtected(String root) {
        return classes().that()
            .resideInAPackage(root + "..")
            .and()
            .areAnnotatedWith(Entity.class)
            .should(haveProtectedNoArgsConstructor())
            .allowEmptyShould(true);
    }

    static ArchRule embeddableIsRecord(String root) {
        return classes().that()
            .resideInAPackage(root + "..")
            .and()
            .areAnnotatedWith(Embeddable.class)
            .should()
            .beRecords()
            .allowEmptyShould(true);
    }

    /** Swagger 어노테이션은 {@code ControllerDocs}에 둔다. 이름이 {@code ControllerDocs}로 끝나는 클래스는 대상이 아니다. */
    static ArchRule controllerUsesNoSwagger(String root) {
        return noClasses().that(controller(root))
            .should()
            .dependOnClassesThat()
            .resideInAPackage("io.swagger.v3.oas.annotations..")
            .allowEmptyShould(true);
    }

    /** 컨트롤러 {@code XxxController}는 같은 패키지의 {@code XxxControllerDocs}를 상속한다. */
    static ArchRule controllerExtendsItsDocs(String root) {
        return classes().that(controller(root))
            .should(extendItsDocs())
            .allowEmptyShould(true);
    }

    /** 요청 매핑 메서드의 이름과 매개변수 타입이 {@code ControllerDocs}에 있어야, 두 곳의 메서드 이름이 같다. */
    static ArchRule controllerMappingMethodsAreInDocs(String root) {
        return methods().that()
            .areDeclaredInClassesThat(controller(root))
            .and()
            .areMetaAnnotatedWith(RequestMapping.class)
            .should(beDeclaredInDocs())
            .allowEmptyShould(true);
    }

    static ArchRule controllerDocsHasTag(String root) {
        return classes().that(controllerDocs(root))
            .should()
            .beAnnotatedWith(Tag.class)
            .allowEmptyShould(true);
    }

    static ArchRule controllerDocsMethodsHaveOperation(String root) {
        return methods().that()
            .areDeclaredInClassesThat(controllerDocs(root))
            .and()
            .haveModifier(JavaModifier.ABSTRACT)
            .should()
            .beAnnotatedWith(Operation.class)
            .allowEmptyShould(true);
    }

    /** 요청 DTO, 응답 DTO, 중첩 record의 필드마다 설명과 예시를 단다. */
    static ArchRule dtoRecordComponentsHaveSchema(String root) {
        return fields().that()
            .areDeclaredInClassesThat(
                DescribedPredicate.and(
                    JavaClass.Predicates.resideInAPackage(root + "..presentation..dto.."),
                    JavaClass.Predicates.RECORDS
                )
            )
            .and()
            .areNotStatic()
            .should()
            .beAnnotatedWith(Schema.class)
            .allowEmptyShould(true);
    }

    /** 구현 계층 {@code Reader}의 공개 메서드는 {@code find}(찾기), {@code exists}(있는지), {@code count}(개수)로 시작한다. */
    static ArchRule readerMethodsStartWithQueryVerb(String root) {
        return methods().that()
            .areDeclaredInClassesThat(
                DescribedPredicate.and(
                    JavaClass.Predicates.resideInAPackage(root + "..implement.."),
                    JavaClass.Predicates.simpleNameEndingWith("Reader")
                )
            )
            .and()
            .arePublic()
            .should(startWithQueryVerb())
            .allowEmptyShould(true);
    }

    /** 테스트의 {@code @Covers} 값이 존재하는 spec의 수용 기준이나 도메인의 규칙 ID를 가리키는지 본다. 클래스와 메서드에 적은 값을 모두 본다. */
    static ArchRule coversValuesMatchSpecs(String root, Path specDir, Path domainDir) {
        return classes().that()
            .resideInAPackage(root + "..")
            .should(haveCoversThatMatchDocs(new SpecIds(specDir, domainDir)))
            .allowEmptyShould(true);
    }

    private static ArchCondition<JavaClass> haveCoversThatMatchDocs(SpecIds ids) {
        return new ArchCondition<>("have @Covers values that point to an existing criterion or rule") {

            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                javaClass.tryGetAnnotationOfType(Covers.class)
                    .ifPresent(covers -> reportInvalid(javaClass.getName(), covers, ids, events));

                for (JavaMethod method : javaClass.getMethods()) {
                    method.tryGetAnnotationOfType(Covers.class)
                        .ifPresent(covers -> reportInvalid(method.getFullName(), covers, ids, events));
                }
            }

        };
    }

    private static void reportInvalid(String owner, Covers covers, SpecIds ids, ConditionEvents events) {
        for (String value : covers.value()) {
            String problem = problemOf(value, ids);

            if (problem != null) {
                events.add(
                    SimpleConditionEvent.violated(
                        covers,
                        owner + " has @Covers value '" + value + "' that " + problem
                    )
                );
            }
        }
    }

    private static String problemOf(String value, SpecIds ids) {
        Matcher criterion = COVERS_CRITERION.matcher(value);

        if (criterion.matches()) {
            String ticket = criterion.group(1);

            if (!ids.hasSpec(ticket)) {
                return "points to ticket " + ticket + " that has no spec file";
            }

            return ids.hasCriterion(ticket, criterion.group(2))
                ? null
                : "points to a criterion that is not in the spec of ticket " + ticket;
        }
        if (COVERS_RULE.matcher(value).matches()) {
            return ids.hasRule(value) ? null : "is not a rule ID defined in the domain docs";
        }

        return "is not in the form 'ticket:AC-n' or 'R-...'";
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

    private static DescribedPredicate<JavaClass> controller(String root) {
        return DescribedPredicate.describe(
            "are controllers",
            javaClass -> javaClass.getPackageName().startsWith(root)
                && javaClass.getPackageName().contains(".presentation")
                && javaClass.getSimpleName().endsWith("Controller")
        );
    }

    private static ArchCondition<JavaClass> extendItsDocs() {
        return new ArchCondition<>("extend its ControllerDocs") {

            @Override
            public void check(JavaClass controller, ConditionEvents events) {
                String docs = controller.getName() + "Docs";
                boolean extendsDocs = controller.getRawSuperclass()
                    .map(JavaClass::getName)
                    .filter(docs::equals)
                    .isPresent();

                if (!extendsDocs) {
                    events.add(
                        SimpleConditionEvent.violated(
                            controller,
                            controller.getName() + " does not extend " + controller.getSimpleName() + "Docs"
                        )
                    );
                }
            }

        };
    }

    private static ArchCondition<JavaMethod> beDeclaredInDocs() {
        return new ArchCondition<>("be declared in its ControllerDocs") {

            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                String[] parameterTypes = method.getRawParameterTypes()
                    .stream()
                    .map(JavaClass::getName)
                    .toArray(String[]::new);
                boolean declared = method.getOwner()
                    .getRawSuperclass()
                    .flatMap(docs -> docs.tryGetMethod(method.getName(), parameterTypes))
                    .isPresent();

                if (!declared) {
                    events.add(
                        SimpleConditionEvent.violated(
                            method,
                            method.getFullName() + " is not declared in " + method.getOwner().getSimpleName() + "Docs"
                        )
                    );
                }
            }

        };
    }

    private static DescribedPredicate<JavaClass> controllerDocs(String root) {
        return DescribedPredicate.describe(
            "are controller docs",
            javaClass -> javaClass.getPackageName().startsWith(root)
                && javaClass.getPackageName().contains(".presentation")
                && javaClass.getSimpleName().endsWith("ControllerDocs")
        );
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

    private static ArchCondition<JavaClass> haveNoConstructorWithParameters() {
        return new ArchCondition<>("have no constructor with parameters") {

            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                javaClass.getConstructors()
                    .stream()
                    .filter(constructor -> !constructor.getRawParameterTypes().isEmpty())
                    .forEach(
                        constructor -> events.add(
                            SimpleConditionEvent
                                .violated(javaClass, javaClass.getName() + " has a constructor with parameters")
                        )
                    );
            }

        };
    }

    private static ArchCondition<JavaClass> haveProtectedNoArgsConstructor() {
        return new ArchCondition<>("have a protected no-args constructor") {

            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                boolean found = javaClass.getConstructors()
                    .stream()
                    .anyMatch(
                        constructor -> constructor.getRawParameterTypes().isEmpty()
                            && constructor.getModifiers().contains(JavaModifier.PROTECTED)
                    );

                if (!found) {
                    events.add(
                        SimpleConditionEvent.violated(
                            javaClass,
                            javaClass.getName() + " does not have a protected no-args constructor"
                        )
                    );
                }
            }

        };
    }

    private static ArchCondition<JavaMethod> startWithQueryVerb() {
        return new ArchCondition<>("start with find, exists or count") {

            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean query = QUERY_VERBS.stream().anyMatch(method.getName()::startsWith);

                if (!query) {
                    events.add(
                        SimpleConditionEvent.violated(
                            method,
                            method.getFullName() + " does not start with find, exists or count"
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
