package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.InviteCodeService;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.dto.request.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(InviteCodeController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class InviteCodeControllerTest {

    private static final Long MEMBER_ID = 7L;
    private static final Long FAMILY_ID = 3L;

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private InviteCodeService inviteCodeService;

    @Covers({"60:AC-1", "89:AC-3"})
    @Test
    void 초대_코드를_만들면_토큰의_회원과_경로의_가족을_넘기고_코드와_만료_시각이_돌아온다() {
        given(inviteCodeService.issueInviteCode(MEMBER_ID, FAMILY_ID)).willReturn(inviteCode());

        MvcTestResult result = mvcTester.post()
            .uri("/v1/families/3/invite-code")
            .with(accessTokenOf(tokenIssuer, MEMBER_ID))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.code", v -> v.assertThat().isEqualTo("A1B2C3"))
            .hasPathSatisfying("$.data.expiresAt", v -> v.assertThat().isEqualTo("2026-12-05T15:20:00"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("89:AC-1")
    @Test
    void 초대_코드를_보면_쓸_수_있는_코드_하나가_돌아온다() {
        given(inviteCodeService.findInviteCode(MEMBER_ID, FAMILY_ID)).willReturn(Optional.of(inviteCode()));

        assertThat(findInviteCode())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.code", v -> v.assertThat().isEqualTo("A1B2C3"))
            .hasPathSatisfying("$.data.expiresAt", v -> v.assertThat().isEqualTo("2026-12-05T15:20:00"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("89:AC-2")
    @Test
    void 쓸_수_있는_코드가_없으면_빈_값이_돌아온다() {
        given(inviteCodeService.findInviteCode(MEMBER_ID, FAMILY_ID)).willReturn(Optional.empty());

        assertThat(findInviteCode())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"61:AC-1", "159:AC-2"})
    @Test
    void 코드를_확인하면_토큰의_회원과_본문의_코드를_넘기고_가족과_참여_여부가_돌아온다() {
        given(inviteCodeService.findInvitedFamily(MEMBER_ID, CheckInviteCode.from("a1b2c3")))
            .willReturn(InvitedFamily.of(family(), false));

        var request = new InviteCodeCheckRequest("a1b2c3");

        assertThat(
            mvcTester.post()
                .uri("/v1/invite-code-checks")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.joined", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    private MvcTestResult findInviteCode() {
        return mvcTester.get()
            .uri("/v1/families/3/invite-code")
            .with(accessTokenOf(tokenIssuer, MEMBER_ID))
            .exchange();
    }

    private InviteCode inviteCode() {
        return InviteCodeFixture.inviteCode()
            .familyId(FAMILY_ID)
            .code("A1B2C3")
            .issuedAt(LocalDateTime.of(2026, 12, 4, 15, 20, 0))
            .create();
    }

    private Family family() {
        return FamilyFixture.family()
            .id(FAMILY_ID)
            .name("우리 가족")
            .leaderId(1L)
            .create();
    }

}
