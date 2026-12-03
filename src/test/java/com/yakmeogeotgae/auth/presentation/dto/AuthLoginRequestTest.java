package com.yakmeogeotgae.auth.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.shared.Covers;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** 요청의 `provider` 검증은 도메인 목록을 복사했다. 도메인에 값이 늘면 요청도 받는지 확인한다. */
class AuthLoginRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers("21:AC-4")
    @ParameterizedTest
    @EnumSource(SocialProvider.class)
    void 도메인이_지원하는_제공자는_모두_받는다(SocialProvider provider) {
        AuthLoginRequest request = new AuthLoginRequest(provider.name(), "token");

        assertThat(violatedFields(request)).doesNotContain("provider");
    }

    private Set<String> violatedFields(AuthLoginRequest request) {
        return validator.validate(request)
            .stream()
            .map(ConstraintViolation::getPropertyPath)
            .map(Object::toString)
            .collect(Collectors.toSet());
    }

}
