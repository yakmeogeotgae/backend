package com.yakmeogeotgae.member.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ControllerSliceTest(MemberController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class MemberControllerTest {

    private static final String MEMBER_RESPONSE = """
        {
          "result": "SUCCESS",
          "data": {"id": "7", "nickname": "콩이 누나", "profileIcon": "ICON_1"},
          "error": null
        }
        """;

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private MemberService memberService;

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
        given(memberService.updateMember(7L, UpdateMemberProfile.of("콩이 누나", "ICON_1"))).willReturn(member(7L));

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

    @Covers("18:AC-7")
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

    private Member member(Long id) {
        Member member = Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true));
        ReflectionTestUtils.setField(member, "id", id);

        return member;
    }

}
