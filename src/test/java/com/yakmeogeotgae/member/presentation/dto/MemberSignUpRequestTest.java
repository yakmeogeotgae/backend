package com.yakmeogeotgae.member.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.shared.Covers;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** 요청의 `provider`와 `profileIcon` 검증은 도메인 목록을 복사했다. 도메인에 값이 늘면 요청도 받는지 확인한다. */
class MemberSignUpRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers("15:AC-8")
    @ParameterizedTest
    @EnumSource(SocialProvider.class)
    void 도메인이_지원하는_제공자는_모두_받는다(SocialProvider provider) {
        MemberSignUpRequest request = request(provider.name(), ProfileIcon.ICON_1.name());

        assertThat(violatedFields(request)).doesNotContain("provider");
    }

    @Covers("15:AC-7")
    @ParameterizedTest
    @EnumSource(ProfileIcon.class)
    void 도메인이_준비한_아이콘은_모두_받는다(ProfileIcon icon) {
        MemberSignUpRequest request = request(SocialProvider.KAKAO.name(), icon.name());

        assertThat(violatedFields(request)).doesNotContain("profileIcon");
    }

    private MemberSignUpRequest request(String provider, String profileIcon) {
        return new MemberSignUpRequest(provider, "token", "콩이 누나", profileIcon, true, true, true);
    }

    private Set<String> violatedFields(MemberSignUpRequest request) {
        return validator.validate(request)
            .stream()
            .map(ConstraintViolation::getPropertyPath)
            .map(Object::toString)
            .collect(java.util.stream.Collectors.toSet());
    }

}
