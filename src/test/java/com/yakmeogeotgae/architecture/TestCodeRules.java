package com.yakmeogeotgae.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.properties.CanBeAnnotated;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.junit.platform.commons.annotation.Testable;

/** {@code .claude/rules/testing.md}의 규칙 가운데 테스트 코드의 클래스 파일로 판정하는 것. */
final class TestCodeRules {

    /** JUnit, Spring, AssertJ의 비활성화 표시. 실행 조건 애너테이션은 이름이 {@code Disabled…}, {@code Enabled…}로 시작한다. */
    private static final Pattern DISABLING = Pattern.compile(
        "org\\.(junit|springframework)\\..*\\.(Disabled|(Disabled|Enabled)(If|On|For|In)\\w*)"
            + "|org\\.(junit|assertj)\\..*\\.\\w*Assumptions"
    );

    private static final List<String> TRANSACTIONAL = List.of(
        "org.springframework.transaction.annotation.Transactional",
        "jakarta.transaction.Transactional"
    );

    private TestCodeRules() {
    }

    static ArchRule noDisabledTests(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..")
            .should()
            .dependOnClassesThat(
                DescribedPredicate.describe(
                    "disable or skip tests",
                    (JavaClass target) -> DISABLING.matcher(target.getName()).matches()
                )
            )
            .allowEmptyShould(true);
    }

    static ArchRule noSleep(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..")
            .should()
            .accessTargetWhere(
                DescribedPredicate.describe(
                    "is sleep of Thread or TimeUnit",
                    (JavaAccess<?> access) -> access.getName().equals("sleep")
                        && (access.getTargetOwner().isAssignableTo(Thread.class)
                            || access.getTargetOwner().isEquivalentTo(TimeUnit.class))
                )
            )
            .allowEmptyShould(true);
    }

    /** 테스트의 트랜잭션은 끝날 때 롤백한다. {@code @DataJpaTest}처럼 {@code @Transactional}을 품은 애너테이션도 같다. */
    static ArchRule noTransactionalTestClasses(String root) {
        return noClasses().that()
            .resideInAPackage(root + "..")
            .should(
                new ArchCondition<JavaClass>("be transactional") {

                    @Override
                    public void check(JavaClass javaClass, ConditionEvents events) {
                        if (isTransactional(javaClass)) {
                            events.add(
                                SimpleConditionEvent.satisfied(javaClass, javaClass.getName() + " is transactional")
                            );
                        }
                    }

                }
            )
            .allowEmptyShould(true);
    }

    static ArchRule noTransactionalTestMethods(String root) {
        return noMethods().that()
            .areDeclaredInClassesThat()
            .resideInAPackage(root + "..")
            .and()
            .areMetaAnnotatedWith(Testable.class)
            .should(
                new ArchCondition<JavaMethod>("be transactional") {

                    @Override
                    public void check(JavaMethod method, ConditionEvents events) {
                        if (isTransactional(method)) {
                            events.add(
                                SimpleConditionEvent.satisfied(method, method.getFullName() + " is transactional")
                            );
                        }
                    }

                }
            )
            .allowEmptyShould(true);
    }

    private static boolean isTransactional(CanBeAnnotated target) {
        return TRANSACTIONAL.stream()
            .anyMatch(name -> target.isAnnotatedWith(name) || target.isMetaAnnotatedWith(name));
    }

}
