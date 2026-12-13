package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ControllerSliceTest(FamilyController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyControllerRemovalTest {

    private static final Long MEMBER_ID = 7L;

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers("62:AC-1")
    @Test
    void 구성원을_내보내면_토큰의_회원과_경로의_가족과_내보낼_회원을_넘기고_빈_데이터가_돌아온다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/3/members/8")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(familyService).removeMember(MEMBER_ID, 3L, 8L);
    }

    @Covers({"62:AC-8", "159:AC-1"})
    @Test
    void 내보낸_사람_목록은_토큰의_회원과_경로의_가족을_넘기고_회원마다_id와_닉네임과_프로필_아이콘이_돌아온다() {
        given(familyService.findBannedMembers(MEMBER_ID, 3L)).willReturn(
            List.of(
                MemberFixture.member()
                    .id(8L)
                    .nickname("콩이 누나")
                    .profileIcon(ProfileIcon.ICON_1)
                    .create()
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/3/bans")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo(8))
            .hasPathSatisfying("$.data[0].nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data[0].profileIcon", v -> v.assertThat().isEqualTo("ICON_1"));
    }

    @Covers("62:AC-9")
    @Test
    void 차단을_풀면_토큰의_회원과_경로의_가족과_차단을_풀_회원을_넘기고_빈_데이터가_돌아온다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/3/bans/8")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull());
        verify(familyService).unbanMember(MEMBER_ID, 3L, 8L);
    }

    @Covers({"62:AC-12", "159:AC-2"})
    @Test
    void 내보내짐_안내_목록은_토큰의_회원을_넘기고_안내마다_가족의_id와_이름이_돌아온다() {
        given(familyService.findRemovalNotices(MEMBER_ID)).willReturn(
            List.of(
                FamilyFixture.family()
                    .id(3L)
                    .name("우리 가족")
                    .create()
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/removal-notices")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].familyId", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data[0].familyName", v -> v.assertThat().isEqualTo("우리 가족"));
    }

    @Covers("62:AC-15")
    @Test
    void 내보내짐_안내를_확인하면_토큰의_회원과_경로의_가족을_넘기고_빈_데이터가_돌아온다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/removal-notices/3")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull());
        verify(familyService).confirmRemovalNotice(MEMBER_ID, 3L);
    }

}
