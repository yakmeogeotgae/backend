package com.yakmeogeotgae.member.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 닉네임을 받는 요청의 검증이 도메인 `Nickname`과 같은 기준인지 확인한다. 규칙의 진리표는 `NicknameTest`가 전부 확인한다. */
class NicknameRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers({"15:AC-3", "15:AC-4"})
    @ParameterizedTest
    @ValueSource(strings = {
        "누", "누나", "  콩이   누나  ", "Mom2", "콩이 누나 2호",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가",
        "  가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가  ",
        "", "   ", "콩이🐶", "ㄱ", "누\t나", "누　나", "누​나",
        "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 요청의_닉네임_검증은_도메인의_닉네임과_같은_판정을_한다(String input) {
        boolean acceptedByDomain = domainError(input) == null;

        assertThat(requestReasons(MemberSignUpRequest.class, input).isEmpty()).isEqualTo(acceptedByDomain);
        assertThat(requestReasons(MemberUpdateRequest.class, input).isEmpty()).isEqualTo(acceptedByDomain);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가", "콩이!"})
    void 요청의_검증이_닉네임을_거절하는_이유는_도메인의_이유와_같다(String input) {
        String reason = domainError(input).getMessage();

        assertThat(requestReasons(MemberSignUpRequest.class, input)).containsExactly(reason);
        assertThat(requestReasons(MemberUpdateRequest.class, input)).containsExactly(reason);
    }

    private List<String> requestReasons(Class<?> request, String input) {
        return validator.validateValue(request, "nickname", input)
            .stream()
            .map(ConstraintViolation::getMessage)
            .toList();
    }

    private CustomException domainError(String input) {
        return catchThrowableOfType(CustomException.class, () -> new Nickname(input));
    }

}
