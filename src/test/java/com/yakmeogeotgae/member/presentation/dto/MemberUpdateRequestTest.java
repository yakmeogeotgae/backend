package com.yakmeogeotgae.member.presentation.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.shared.Covers;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** 요청의 `profileIcon` 검증은 도메인 목록을 복사했다. 도메인에 값이 늘면 요청도 받는지 확인한다. */
class MemberUpdateRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Covers("18:AC-1")
    @ParameterizedTest
    @EnumSource(ProfileIcon.class)
    void 도메인이_준비한_아이콘은_모두_받는다(ProfileIcon icon) {
        MemberUpdateRequest request = new MemberUpdateRequest("콩이 누나", icon.name());

        assertThat(validator.validate(request)).isEmpty();
    }

}
