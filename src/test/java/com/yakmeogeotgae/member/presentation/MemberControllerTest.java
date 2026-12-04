package com.yakmeogeotgae.member.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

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
    private static final String MEMBER_RESPONSE = """
        {
          "result": "SUCCESS",
          "data": {"id": "7", "nickname": "콩이 누나", "profileIcon": "ICON_1"},
          "error": null
        }
        """;

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;
    private final JwtProperties jwtProperties;

    @MockitoBean
    private MemberService memberService;

    @Covers("15:AC-1")
    @Test
    void 가입하면_서버_토큰_두_개와_회원이_돌아온다() {
        given(memberService.signUp(CONSENT, SOCIAL, PROFILE))
            .willReturn(SignUpResult.of(member(7L), TokenResponse.of("access-1", "refresh-1")));

        mvcTester.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .content(SIGN_UP_REQUEST)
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

    @Covers({"15:AC-3", "15:AC-4", "15:AC-6", "15:AC-7", "19:AC-9", "19:AC-10", "R-MEMBER-3"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "nickname|\"콩이🐶\"",
        "termsAgreed|false",
        "privacyAgreed|false",
        "ageConfirmed|false",
        "profileIcon|\"ICON_9\"",
        "profileIcon|\"icon_1\"",
        "provider|\"GOOGLE\"",
        "provider|\"kakao\"",
        "provider|1"})
    void 가입의_값이_규칙에_맞지_않으면_서비스를_부르지_않고_필드와_사유를_돌려준다(String field, String jsonValue) {
        String body = SIGN_UP_REQUEST.replaceAll("\"" + field + "\": [^,\\n]+", "\"" + field + "\": " + jsonValue);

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
        verifyNoInteractions(memberService);
    }

    @Covers("16:AC-1")
    @Test
    void 내_정보를_조회하면_토큰의_회원의_ID_닉네임_프로필_아이콘이_돌아온다() {
        given(memberService.findMember(7L)).willReturn(member(7L));

        mvcTester.get()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, bearerOf(7L))
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo(MEMBER_RESPONSE, JsonCompareMode.STRICT);
    }

    @Covers("18:AC-1")
    @Test
    void 내_정보를_바꾸면_보낸_두_값을_넘기고_바뀐_내_정보가_돌아온다() {
        given(memberService.updateMember(7L, UpdateMemberProfile.of("콩이 누나", ProfileIcon.ICON_1)))
            .willReturn(member(7L));

        MvcTestResult result = update(bodyOf("콩이 누나", "ICON_1"));

        assertThat(result).hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo(MEMBER_RESPONSE, JsonCompareMode.STRICT);
    }

    @Covers("18:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 닉네임이_0자나_31자인_변경은_서비스를_부르지_않고_거절한다(String nickname) {
        MvcTestResult result = update(bodyOf(nickname, "ICON_1"));

        assertRejected(result, "nickname");
    }

    @Covers("18:AC-6")
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "한글 낱자, ㅋㅋ",
        "나눠 입력된 한글, 누",
        "기호, 누나!",
        "이모지, 엄마🐶",
        "한자, 母",
        "일본어, ママ",
        "보이지 않는 문자, 누​나"})
    void 닉네임에_받지_않는_문자가_있는_변경은_서비스를_부르지_않고_거절한다(String 조건, String nickname) {
        MvcTestResult result = update(bodyOf(nickname, "ICON_1"));

        assertRejected(result, "nickname");
    }

    @Covers({"18:AC-7", "19:AC-10", "R-MEMBER-3"})
    @ParameterizedTest
    @ValueSource(strings = {"ICON_9", "icon_1", ""})
    void 준비된_아이콘이_아닌_코드로의_변경은_서비스를_부르지_않고_거절한다(String profileIcon) {
        MvcTestResult result = update(bodyOf("누나", profileIcon));

        assertRejected(result, "profileIcon");
    }

    @Covers("18:AC-8")
    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '\'', value = {
        "{\"profileIcon\": \"ICON_2\"}; nickname",
        "{\"nickname\": null, \"profileIcon\": \"ICON_2\"}; nickname",
        "{\"nickname\": \"누나\"}; profileIcon",
        "{\"nickname\": \"누나\", \"profileIcon\": null}; profileIcon"})
    void 값이_없거나_null인_변경은_서비스를_부르지_않고_거절한다(String body, String field) {
        MvcTestResult result = update(body);

        assertRejected(result, field);
    }

    @Covers("18:AC-9")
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
            .header(HttpHeaders.AUTHORIZATION, bearerOf(7L))
            .exchange();

        assertThat(result).hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {"result": "SUCCESS", "data": null, "error": null}
                """, JsonCompareMode.STRICT);
        verify(memberService).withdraw(7L, RevokeAppleToken.of(null, null));
    }

    @Covers("68:AC-1")
    @Test
    void 인가_코드와_ID_토큰을_담아_탈퇴하면_두_값으로_탈퇴시키고_빈_데이터가_돌아온다() {
        MvcTestResult result = mvcTester.delete()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, bearerOf(7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"authorizationCode": "c1a2b3.0.abcd.code", "identityToken": "eyJraWQi.payload.signature"}
                """)
            .exchange();

        assertThat(result).hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {"result": "SUCCESS", "data": null, "error": null}
                """, JsonCompareMode.STRICT);
        verify(memberService).withdraw(7L, RevokeAppleToken.of("c1a2b3.0.abcd.code", "eyJraWQi.payload.signature"));
    }

    private void assertRejected(MvcTestResult result, String field) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"error": {"code": "DEFAULT_VALIDATION_FAILED", "data": [{"field": "%s"}]}}
                """.formatted(field));
        assertThat(result).bodyJson().extractingPath("$.error.data[0].reason").asString().isNotBlank();
        verifyNoInteractions(memberService);
    }

    private MvcTestResult update(String body) {
        return mvcTester.patch()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, bearerOf(7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private String bodyOf(String nickname, String profileIcon) {
        return "{\"nickname\": \"%s\", \"profileIcon\": \"%s\"}".formatted(nickname, profileIcon);
    }

    private String bearerOf(Long memberId) {
        return "Bearer " + tokenIssuer.issueAccessToken(memberId, 11L);
    }

    @Covers("16:AC-8")
    @ParameterizedTest(name = "{0}")
    @MethodSource("공개_경로에_붙는_헤더")
    void 가입은_토큰이_없거나_유효하지_않아도_인증을_요구하지_않는다(String 상황, Function<JwtProperties, String> authorization) {
        MockMvcTester.MockMvcRequestBuilder request = mvcTester.post().uri("/v1/members");
        String header = authorization.apply(jwtProperties);

        if (header != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, header);
        }

        assertSignUpReachesController(request);
    }

    /** 만료된 토큰은 서버와 같은 서명 키로 만들어야 서명이 아니라 만료로 거절된다. 그래서 주입받은 설정으로 만든다. */
    private static Stream<Arguments> 공개_경로에_붙는_헤더() {
        Function<JwtProperties, String> none = properties -> null;
        Function<JwtProperties, String> invalid = properties -> "Bearer not-a-jwt";
        Function<JwtProperties, String> expired = properties -> {
            Clock past = Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), ZoneOffset.UTC);

            return "Bearer " + new TokenIssuer(properties, past).issueAccessToken(7L, 11L);
        };

        return Stream.of(
            Arguments.of("Authorization 헤더가 없다", none),
            Arguments.of("유효하지 않은 토큰이 붙었다", invalid),
            Arguments.of("만료된 토큰이 붙었다", expired)
        );
    }

    /** 본문이 비어 요청 검증이 거절한다. 인증이 먼저 거절하지 않고 컨트롤러까지 온 것을 확인한다. */
    private void assertSignUpReachesController(MockMvcTester.MockMvcRequestBuilder request) {
        MvcTestResult result = request.contentType(MediaType.APPLICATION_JSON).content("{}").exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"error": {"code": "DEFAULT_VALIDATION_FAILED"}}
                """);
    }

    // 응답의 닉네임과 프로필 아이콘(MEMBER_RESPONSE 등)과 같은 값이다.
    private Member member(Long id) {
        return MemberFixture.member()
            .id(id)
            .nickname("콩이 누나")
            .profileIcon(ProfileIcon.ICON_1)
            .create();
    }

}
