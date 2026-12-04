package com.yakmeogeotgae.family.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import com.yakmeogeotgae.family.application.dto.InvitedFamily;
import com.yakmeogeotgae.family.application.dto.JoinFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ControllerSliceTest(FamilyController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyControllerJoinTest {

    private static final Long MEMBER_ID = 7L;
    private static final Long FAMILY_ID = 3L;
    private static final String BODY = """
        {"code": "a1b2c3"}
        """;

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers("61:AC-1")
    @Test
    void 코드를_확인하면_토큰의_회원과_본문의_코드를_넘기고_가족과_참여_여부가_돌아온다() {
        given(familyService.findInvitedFamily(MEMBER_ID, CheckInviteCode.from("a1b2c3")))
            .willReturn(InvitedFamily.of(family(), false));

        var result = post("/v1/invite-code-checks");

        assertThat(result).hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {"id": "3", "name": "우리 가족", "joined": false},
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    @Covers("61:AC-5")
    @Test
    void 코드로_참여하면_토큰의_회원과_경로의_가족과_본문의_코드를_넘기고_참여한_가족이_돌아온다() {
        given(familyService.joinFamily(MEMBER_ID, JoinFamily.of(FAMILY_ID, "a1b2c3"))).willReturn(family());

        var result = post("/v1/families/3/members");

        assertThat(result).hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {"id": "3", "name": "우리 가족", "leader": false},
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    private MvcTestResult post(String uri) {
        return mvcTester.post()
            .uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenIssuer.issueAccessToken(MEMBER_ID, 11L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(BODY)
            .exchange();
    }

    private Family family() {
        return FamilyFixture.family()
            .id(FAMILY_ID)
            .name("우리 가족")
            .leaderId(1L)
            .create();
    }

}
