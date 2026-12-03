package com.yakmeogeotgae.member.presentation;

import static org.mockito.BDDMockito.given;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ControllerSliceTest(MemberController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class MemberControllerTest {

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private MemberService memberService;

    @Covers("16:AC-1")
    @Test
    void 내_정보를_조회하면_토큰의_회원의_ID_닉네임_프로필_아이콘이_돌아온다() {
        given(memberService.findMember(7L)).willReturn(member(7L));
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        mvcTester.get()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {"id": "7", "nickname": "콩이 누나", "profileIcon": "ICON_1"},
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    private Member member(Long id) {
        Member member = Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true));
        ReflectionTestUtils.setField(member, "id", id);

        return member;
    }

}
