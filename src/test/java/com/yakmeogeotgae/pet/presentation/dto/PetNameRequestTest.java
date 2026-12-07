package com.yakmeogeotgae.pet.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 요청의 검증이 도메인 `PetName`과 같은 기준인지 확인한다. 규칙의 경우는 `PetNameTest`가 확인한다. */
class PetNameRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers({"107:AC-2", "107:AC-3", "108:AC-1", "108:AC-3"})
    @ParameterizedTest
    @ValueSource(strings = {
        "  큰   보리  ",
        "  가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가  ",
        "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가",
        "보리!", "ㄱ", "큰\t보리", "큰　보리"})
    void 요청의_반려동물_이름_검증은_도메인의_반려동물_이름과_같은_판정을_한다(String input) {
        var accepted = domainError(input) == null;

        assertThat(requestReasons(PetRegisterRequest.class, input).isEmpty()).isEqualTo(accepted);
        assertThat(requestReasons(PetUpdateRequest.class, input).isEmpty()).isEqualTo(accepted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가", "보리!"})
    void 요청의_검증이_반려동물_이름을_거절하는_이유는_도메인의_이유와_같다(String input) {
        var reason = domainError(input).getMessage();

        assertThat(requestReasons(PetRegisterRequest.class, input)).containsExactly(reason);
        assertThat(requestReasons(PetUpdateRequest.class, input)).containsExactly(reason);
    }

    private List<String> requestReasons(Class<?> requestType, String input) {
        return validator.validateValue(requestType, "name", input)
            .stream()
            .map(ConstraintViolation::getMessage)
            .toList();
    }

    private CustomException domainError(String input) {
        return catchThrowableOfType(CustomException.class, () -> new PetName(input));
    }

}
