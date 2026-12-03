package com.yakmeogeotgae.member.presentation.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 요청의 검증이 도메인 `Nickname`과 같은 기준인지 확인한다. 규칙의 진리표는 `NicknameTest`가 전부 확인한다. */
class NicknameFormatValidatorTest {

    private final NicknameFormatValidator validator = new NicknameFormatValidator();
    private final ConstraintValidatorContext context = mock(
        ConstraintValidatorContext.class,
        invocation -> invocation.getMethod()
            .getReturnType()
            .equals(ConstraintValidatorContext.ConstraintViolationBuilder.class)
                ? mock(ConstraintValidatorContext.ConstraintViolationBuilder.class)
                : null
    );

    @Covers({"15:AC-3", "15:AC-4"})
    @ParameterizedTest
    @ValueSource(strings = {
        "누", "누나", "  콩이   누나  ", "Mom2", "콩이 누나 2호",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가",
        "  가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가  ",
        "", "   ", "콩이🐶", "ㄱ", "누\t나", "누　나", "누​나",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 요청의_닉네임_검증은_도메인의_닉네임과_같은_판정을_한다(String input) {
        assertThat(validator.isValid(input, context)).isEqualTo(acceptedByDomain(input));
    }

    private boolean acceptedByDomain(String input) {
        try {
            new Nickname(input);

            return true;
        } catch (CustomException e) {
            return false;
        }
    }

}
