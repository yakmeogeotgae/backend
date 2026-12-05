package com.yakmeogeotgae.member.presentation;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.application.dto.ChooseNextLeaders;
import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.presentation.dto.MemberUpdateRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest.NextLeader;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(MemberController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class MemberControllerTest {

    private static final String SIGN_UP_REQUEST = """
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
    private static final NewSocialAccount SOCIAL = NewSocialAccount.of(SocialProvider.KAKAO, "kakao-token-1");
    private static final NewMemberProfile PROFILE = NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1);

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private MemberService memberService;

    @Covers("15:AC-1")
    @Test
    void 가입하면_서버_토큰_두_개와_회원이_돌아온다() {
        given(memberService.signUp(CONSENT, SOCIAL, PROFILE))
            .willReturn(SignUpResult.of(member(7L), TokenResponse.of("access-1", "refresh-1")));

        var request = signUpRequest()
            .providerToken("kakao-token-1")
            .nickname("콩이 누나")
            .profileIcon(ProfileIcon.ICON_1)
            .create();

        assertThat(
            mvcTester.post()
                .uri("/v1/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.accessToken", v -> v.assertThat().isEqualTo("access-1"))
            .hasPathSatisfying("$.data.refreshToken", v -> v.assertThat().isEqualTo("refresh-1"))
            .hasPathSatisfying("$.data.member.id", v -> v.assertThat().isEqualTo("7"))
            .hasPathSatisfying("$.data.member.nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data.member.profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("15:AC-4")
    @Test
    void 가입의_닉네임이_규칙에_맞지_않으면_서비스를_부르지_않고_필드와_사유를_돌려준다() {
        String body = SIGN_UP_REQUEST.replace("콩이 누나", "콩이🐶");

        MvcTestResult result = mvcTester.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo("nickname"))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(memberService);
    }

    @Covers("16:AC-1")
    @Test
    void 내_정보를_조회하면_토큰의_회원의_ID_닉네임_프로필_아이콘이_돌아온다() {
        given(memberService.findMember(7L)).willReturn(member(7L));

        assertThat(
            mvcTester.get()
                .uri("/v1/members/me")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("7"))
            .hasPathSatisfying("$.data.nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data.profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("18:AC-1")
    @Test
    void 내_정보를_바꾸면_보낸_두_값을_넘기고_바뀐_내_정보가_돌아온다() {
        given(memberService.updateMember(7L, UpdateMemberProfile.of("콩이 누나", ProfileIcon.ICON_1)))
            .willReturn(member(7L));

        var request = new MemberUpdateRequest("콩이 누나", ProfileIcon.ICON_1);

        MvcTestResult result = update(objectMapper.writeValueAsString(request));

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("7"))
            .hasPathSatisfying("$.data.nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data.profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"18:AC-7", "18:AC-9", "19:AC-10", "R-MEMBER-3"})
    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '\'', value = {
        "{\"nickname\": \"누나!\", \"profileIcon\": \"ICON_2\"}; nickname",
        "{\"nickname\": \"누나\", \"profileIcon\": \"ICON_9\"}; profileIcon"})
    void 두_값_중_하나가_어긋난_변경은_어긋난_필드만_알려_주고_거절한다(String body, String field) {
        MvcTestResult result = update(body);

        assertRejected(result, field);
    }

    @Covers({"20:AC-1", "68:AC-3"})
    @Test
    void 본문_없이_탈퇴하면_토큰의_회원을_해지할_값_없이_탈퇴시키고_빈_데이터가_돌아온다() {
        MvcTestResult result = mvcTester.delete()
            .uri("/v1/members/me")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(memberService).withdraw(7L, ChooseNextLeaders.from(Map.of()), RevokeAppleToken.of(null, null));
    }

    @Covers("68:AC-1")
    @Test
    void 인가_코드와_ID_토큰을_담아_탈퇴하면_두_값으로_탈퇴시키고_빈_데이터가_돌아온다() {
        var request = new MemberWithdrawRequest("c1a2b3.0.abcd.code", "eyJraWQi.payload.signature", null);

        MvcTestResult result = mvcTester.delete()
            .uri("/v1/members/me")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(memberService).withdraw(
            7L,
            ChooseNextLeaders.from(Map.of()),
            RevokeAppleToken.of("c1a2b3.0.abcd.code", "eyJraWQi.payload.signature")
        );
    }

    @Covers("65:AC-4")
    @Test
    void 다음_가족장을_담아_탈퇴하면_가족마다_먼저_담은_구성원을_넘긴다() {
        var request = new MemberWithdrawRequest(
            null,
            null,
            List.of(new NextLeader(1L, 5L), new NextLeader(2L, 6L), new NextLeader(1L, 9L))
        );

        MvcTestResult result = withdraw(objectMapper.writeValueAsString(request));

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK);
        verify(memberService)
            .withdraw(7L, ChooseNextLeaders.from(Map.of(1L, 5L, 2L, 6L)), RevokeAppleToken.of(null, null));
    }

    @Covers("65:AC-5")
    @Test
    void 다음_가족장을_골라야_하는_탈퇴는_충돌과_그_사유의_코드로_거절한다() {
        willThrow(new CustomException(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED))
            .given(memberService)
            .withdraw(7L, ChooseNextLeaders.from(Map.of()), RevokeAppleToken.of(null, null));

        MvcTestResult result = mvcTester.delete()
            .uri("/v1/members/me")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .extractingPath("$.error.code")
            .isEqualTo("FAMILY_NEXT_LEADER_REQUIRED");
    }

    @Covers("65:AC-6")
    @Test
    void 다음_가족장의_항목이나_필드가_없는_탈퇴는_그_항목이나_필드를_알려_주고_거절한다() {
        MvcTestResult result = withdraw("{\"nextLeaders\": [{\"memberId\": \"5\"}]}");

        assertRejected(result, "nextLeaders[0].familyId");
    }

    private MvcTestResult withdraw(String body) {
        return mvcTester.delete()
            .uri("/v1/members/me")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private void assertRejected(MvcTestResult result, String field) {
        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo(field))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(memberService);
    }

    private MvcTestResult update(String body) {
        return mvcTester.patch()
            .uri("/v1/members/me")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    /** 본문이 비어 요청 검증이 거절한다. 인증이 먼저 거절하지 않고 컨트롤러까지 온 것을 확인한다. */
    @Covers("16:AC-8")
    @Test
    void 가입은_유효하지_않은_토큰이_붙어_있어도_인증을_요구하지_않는다() {
        MvcTestResult result = mvcTester.post()
            .uri("/v1/members")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"));
    }

    // 응답에서 확인하는 닉네임, 프로필 아이콘과 같은 값이다.
    private Member member(Long id) {
        return MemberFixture.member()
            .id(id)
            .nickname("콩이 누나")
            .profileIcon(ProfileIcon.ICON_1)
            .create();
    }

}
