package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyMemberService;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.dto.command.JoinFamily;
import com.yakmeogeotgae.family.dto.request.FamilyJoinRequest;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(FamilyMemberController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyMemberControllerTest {

    private static final Long MEMBER_ID = 7L;
    private static final Long FAMILY_ID = 3L;

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyMemberService familyMemberService;

    @Covers({"59:AC-1", "159:AC-1"})
    @Test
    void 구성원_목록은_경로의_가족과_토큰의_회원을_넘기고_구성원마다_닉네임과_프로필_아이콘과_가족장인지가_돌아온다() {
        Family family = family(3L, "우리 가족", 7L);
        var members = List.of(
            member(7L, "콩이 누나", ProfileIcon.ICON_1),
            member(8L, "콩이 형", ProfileIcon.ICON_2)
        );
        given(familyMemberService.findMembers(7L, 3L)).willReturn(FamilyWithMembers.of(family, members));

        MvcTestResult result = mvcTester.get()
            .uri("/v1/families/3/members")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo(7))
            .hasPathSatisfying("$.data[0].nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data[0].profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo(8))
            .hasPathSatisfying("$.data[1].nickname", v -> v.assertThat().isEqualTo("콩이 형"))
            .hasPathSatisfying("$.data[1].profileIcon", v -> v.assertThat().isEqualTo("ICON_2"))
            .hasPathSatisfying("$.data[1].leader", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"61:AC-5", "159:AC-2"})
    @Test
    void 코드로_참여하면_토큰의_회원과_경로의_가족과_본문의_코드를_넘기고_참여한_가족이_돌아온다() {
        given(familyMemberService.joinFamily(MEMBER_ID, JoinFamily.of(FAMILY_ID, "a1b2c3")))
            .willReturn(family(FAMILY_ID, "우리 가족", 1L));

        var request = new FamilyJoinRequest("a1b2c3");

        assertThat(
            mvcTester.post()
                .uri("/v1/families/3/members")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("63:AC-2")
    @Test
    void 입력_제한에_걸린_참여는_제한_오류와_풀리는_시각이_돌아온다() {
        given(familyMemberService.joinFamily(MEMBER_ID, JoinFamily.of(FAMILY_ID, "a1b2c3"))).willThrow(
            CustomException.withData(
                ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED,
                Map.of("blockedUntil", LocalDateTime.of(2026, 12, 5, 10, 22, 0))
            )
        );

        var request = new FamilyJoinRequest("a1b2c3");

        assertThat(
            mvcTester.post()
                .uri("/v1/families/3/members")
                .with(accessTokenOf(tokenIssuer, MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("ERROR"))
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("FAMILY_INVITE_ATTEMPT_LIMITED"))
            .hasPathSatisfying("$.error.data.blockedUntil", v -> v.assertThat().isEqualTo("2026-12-05T10:22:00"));
    }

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
        verify(familyMemberService).removeMember(MEMBER_ID, 3L, 8L);
    }

    @Covers({"62:AC-8", "159:AC-1"})
    @Test
    void 내보낸_사람_목록은_토큰의_회원과_경로의_가족을_넘기고_회원마다_id와_닉네임과_프로필_아이콘이_돌아온다() {
        given(familyMemberService.findBannedMembers(MEMBER_ID, 3L)).willReturn(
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
        verify(familyMemberService).unbanMember(MEMBER_ID, 3L, 8L);
    }

    @Covers({"62:AC-12", "159:AC-2"})
    @Test
    void 내보내짐_안내_목록은_토큰의_회원을_넘기고_안내마다_가족의_id와_이름이_돌아온다() {
        given(familyMemberService.findRemovalNotices(MEMBER_ID)).willReturn(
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
        verify(familyMemberService).confirmRemovalNotice(MEMBER_ID, 3L);
    }

    private Member member(Long id, String nickname, ProfileIcon profileIcon) {
        return MemberFixture.member()
            .id(id)
            .nickname(nickname)
            .profileIcon(profileIcon)
            .create();
    }

    private Family family(Long id, String name, Long leaderId) {
        return FamilyFixture.family()
            .id(id)
            .name(name)
            .leaderId(leaderId)
            .create();
    }

}
