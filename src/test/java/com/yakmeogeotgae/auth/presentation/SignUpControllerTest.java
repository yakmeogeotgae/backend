package com.yakmeogeotgae.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yakmeogeotgae.auth.application.SignUpService;
import com.yakmeogeotgae.auth.application.dto.NewMemberProfile;
import com.yakmeogeotgae.auth.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.auth.application.dto.NewSocialAccount;
import com.yakmeogeotgae.auth.application.dto.SignUpResult;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ControllerSliceTest(SignUpController.class)
@RequiredArgsConstructor
class SignUpControllerTest {

    private static final String REQUEST = """
        {
          "provider": "KAKAO",
          "providerToken": "kakao-token-1",
          "nickname": "콩이 누나",
          "profileIcon": "ICON_1",
          "termsAgreed": true,
          "privacyAgreed": true,
          "ageConfirmed": true
        }
        """;
    private static final NewSignUpConsent CONSENT = NewSignUpConsent.of(true, true, true);
    private static final NewSocialAccount SOCIAL = NewSocialAccount.of("KAKAO", "kakao-token-1");
    private static final NewMemberProfile PROFILE = NewMemberProfile.of("콩이 누나", "ICON_1");

    private final MockMvcTester mvcTester;

    @MockitoBean
    private SignUpService signUpService;

    @Covers("15:AC-1")
    @Test
    void 가입하면_서버_토큰_두_개와_회원이_돌아온다() {
        given(signUpService.signUp(CONSENT, SOCIAL, PROFILE))
            .willReturn(SignUpResult.of(member(7L), TokenResponse.of("access-1", "refresh-1")));

        mvcTester.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .content(REQUEST)
            .assertThat()
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {
                    "accessToken": "access-1",
                    "refreshToken": "refresh-1",
                    "member": {"id": "7", "nickname": "콩이 누나", "profileIcon": "ICON_1"}
                  },
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    @Covers({"15:AC-3", "15:AC-4", "15:AC-6", "15:AC-7", "15:AC-8"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "nickname|\"콩이🐶\"",
        "termsAgreed|false",
        "privacyAgreed|false",
        "ageConfirmed|false",
        "profileIcon|\"ICON_9\"",
        "provider|\"APPLE\""})
    void 값이_규칙에_맞지_않으면_서비스를_부르지_않고_필드와_사유를_돌려준다(String field, String jsonValue) {
        String body = REQUEST.replaceAll("\"" + field + "\": [^,\\n]+", "\"" + field + "\": " + jsonValue);

        MvcTestResult result = mvcTester.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isLenientlyEqualTo(
                """
                    {"error": {"code": "DEFAULT_VALIDATION_FAILED", "data": [{"field": "%s"}]}}
                    """.formatted(field)
            );
        assertThat(result).bodyJson().extractingPath("$.error.data[0].reason").asString().isNotBlank();
        verifyNoInteractions(signUpService);
    }

    private Member member(Long id) {
        Member member = Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true));
        ReflectionTestUtils.setField(member, "id", id);

        return member;
    }

}
