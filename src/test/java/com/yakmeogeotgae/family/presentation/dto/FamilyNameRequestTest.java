package com.yakmeogeotgae.family.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 요청의 검증이 도메인 `FamilyName`과 같은 기준인지 확인한다. 규칙의 진리표는 `FamilyNameTest`가 전부 확인한다. */
class FamilyNameRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers({"58:AC-2", "58:AC-3", "58:AC-4"})
    @ParameterizedTest
    @ValueSource(strings = {
        "집", "본가", "  우리   가족  ", "Home2", "콩이네 2호",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가",
        "  가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가  ",
        "", "   ", "우리집🐶", "ㄱ", "우리집!", "漢字", "ひらがな", "한", "우리\t집", "우리　집", "우리​집",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 요청의_가족_이름_검증은_도메인의_가족_이름과_같은_판정을_한다(String input) {
        assertThat(requestReasons(input).isEmpty()).isEqualTo(domainError(input) == null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가", "우리집!"})
    void 요청의_검증이_가족_이름을_거절하는_이유는_도메인의_이유와_같다(String input) {
        assertThat(requestReasons(input)).containsExactly(domainError(input).getMessage());
    }

    private List<String> requestReasons(String input) {
        return validator.validateValue(FamilyCreateRequest.class, "name", input)
            .stream()
            .map(ConstraintViolation::getMessage)
            .toList();
    }

    private CustomException domainError(String input) {
        return catchThrowableOfType(CustomException.class, () -> new FamilyName(input));
    }

}
