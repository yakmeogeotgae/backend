package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.architecture.SourceRules.Source;
import com.yakmeogeotgae.shared.Covers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 소스를 읽는 검사가 어기는 코드를 찾는지 확인한다. 예시 코드는 메서드의 본문이다. */
class SourceRulesTest {

    private static final String MAIN = "src/main/java/order/Order.java";
    private static final String TEST = "src/test/java/order/OrderTest.java";

    @Covers("83:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {
        "var count = 1;",
        "final var count = 1;",
        "@SuppressWarnings(\"unused\") var count = 1;",
        "for (var item : java.util.List.of(1)) { }",
        "for (var i = 0; i < 1; i++) { }",
        "try (var stream = java.util.stream.Stream.of(1)) { }",
        "Object found = null; if (found instanceof Point(var x, var y)) { }",
        "java.util.function.BinaryOperator<Integer> sum = (var left, var right) -> left + right;"})
    void 테스트_코드_밖에서_var를_쓰면_var_검사가_찾는다(String body) {
        List<String> found = SourceRules.varUses(List.of(sourceOf(MAIN, body)));

        assertThat(found).isNotEmpty()
            .allMatch(violation -> violation.startsWith(MAIN + ":3"));
    }

    @Covers("83:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {
        "int var = 1;",
        "String text = \"var count = 1;\";",
        "java.util.function.UnaryOperator<Integer> same = value -> value;"})
    void 타입을_적은_선언과_문자열_안의_var는_var_검사가_찾지_않는다(String body) {
        assertThat(SourceRules.varUses(List.of(sourceOf(MAIN, body)))).isEmpty();
    }

    @Covers("83:AC-10")
    @ParameterizedTest
    @ValueSource(strings = {"var count = 1;"})
    void 테스트_코드의_var는_var_검사가_찾지_않는다(String body) {
        assertThat(SourceRules.varUses(List.of(sourceOf(TEST, body)))).isEmpty();
    }

    @Covers("83:AC-8")
    @ParameterizedTest
    @ValueSource(strings = {
        "MemberFixture.member().nickname(\"콩이\").create();",
        "MemberFixture.member().nickname(\"콩이\")\n.create();",
        "MemberFixture.member()\n.nickname(\"콩이\").create();",
        "save(MemberFixture.member().nickname(\"콩이\").create());",
        "Item.builder().name(\"콩이\").build();",
        "Item.builder()\n.name(\n\"콩이\"\n).build();",
        "builder().name(\"콩이\").build();",
        "java.net.http.HttpClient.newBuilder().connectTimeout(timeout).build();"})
    void 값을_넣는_빌더나_Fixture의_체이닝에서_호출_둘이_한_줄에_있으면_줄바꿈_검사가_찾는다(String body) {
        assertThat(SourceRules.unbrokenChains(List.of(sourceOf(TEST, body)))).hasSize(1)
            .allMatch(violation -> violation.startsWith(TEST + ":"));
    }

    @Covers("83:AC-8")
    @Test
    void 정적_import한_Fixture의_호출로_시작한_체이닝도_줄바꿈_검사가_찾는다() {
        Source source = new Source(
            TEST,
            """
                import static order.MemberFixture.member;

                class OrderTest {
                    void order() {
                        member().nickname("콩이").create();
                    }
                }
                """
        );

        assertThat(SourceRules.unbrokenChains(List.of(source))).containsExactly(
            TEST + ":5: member().nickname(\"콩이\").create();"
        );
    }

    @Covers("83:AC-9")
    @ParameterizedTest
    @ValueSource(strings = {
        "MemberFixture.member()\n.nickname(\"콩이\")\n.create();",
        "MemberFixture\n.member()\n.nickname(\"콩이\")\n.create();",
        "Item.builder()\n.name(\n\"콩이\"\n)\n.build();",
        "MemberFixture.member().create();",
        "Item.builder().build();",
        "ResponseCookie.builder(\"name\", \"value\").build();",
        "rules.dtoRecordHasPrivateBuilder(root).check(classes);",
        "accessTokenBuilder(\"7\").signWith(key).compact();",
        "memberFixture.nickname(\"콩이\").create();",
        "mvcTester.post().uri(\"/v1/orders\").exchange();"})
    void 호출마다_줄을_나눴거나_값을_넣는_빌더나_Fixture의_체이닝이_아니면_줄바꿈_검사가_찾지_않는다(String body) {
        assertThat(SourceRules.unbrokenChains(List.of(sourceOf(TEST, body)))).isEmpty();
    }

    /** 본문은 셋째 줄부터다. */
    private static Source sourceOf(String path, String body) {
        return new Source(path, "class Order {\n    void order() {\n" + body + "\n    }\n}\n");
    }

}
