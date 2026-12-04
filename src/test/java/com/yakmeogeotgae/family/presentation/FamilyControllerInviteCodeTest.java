package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ControllerSliceTest(FamilyController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyControllerInviteCodeTest {

    private static final Long MEMBER_ID = 7L;
    private static final Long FAMILY_ID = 3L;

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers("60:AC-1")
    @Test
    void 초대_코드를_만들면_토큰의_회원과_경로의_가족을_넘기고_코드와_만료_시각이_돌아온다() {
        given(familyService.issueInviteCode(MEMBER_ID, FAMILY_ID)).willReturn(inviteCode());

        MvcTestResult result = mvcTester.post()
            .uri("/v1/families/3/invite-codes")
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

    @Covers("60:AC-3")
    @Test
    void 초대_코드를_보면_쓸_수_있는_코드가_목록으로_돌아온다() {
        given(familyService.findInviteCodes(MEMBER_ID, FAMILY_ID)).willReturn(List.of(inviteCode()));

        assertThat(findInviteCodes())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].code", v -> v.assertThat().isEqualTo("A1B2C3"))
            .hasPathSatisfying("$.data[0].expiresAt", v -> v.assertThat().isEqualTo("2026-12-05T15:20:00"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("60:AC-5")
    @Test
    void 쓸_수_있는_코드가_없으면_빈_목록이_돌아온다() {
        given(familyService.findInviteCodes(MEMBER_ID, FAMILY_ID)).willReturn(List.of());

        assertThat(findInviteCodes())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().asArray().isEmpty())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    private MvcTestResult findInviteCodes() {
        return mvcTester.get()
            .uri("/v1/families/3/invite-codes")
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

}
