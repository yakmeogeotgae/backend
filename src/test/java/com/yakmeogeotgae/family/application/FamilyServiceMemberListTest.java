package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceMemberListTest {

    private final FamilyService familyService;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("59:AC-1")
    @Test
    void 가족장이_구성원_목록을_요청하면_구성원마다_닉네임과_프로필_아이콘과_가족장인지를_본다() {
        Long leaderId = saveMember("콩이 누나", ProfileIcon.ICON_1);
        Long memberId = saveMember("콩이 형", ProfileIcon.ICON_2);
        Family family = createFamily(leaderId);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        FamilyWithMembers found = familyService.findMembers(leaderId, family.getId());

        assertThat(found.members())
            .extracting(
                Member::getId,
                member -> member.getNickname().value(),
                Member::getProfileIcon,
                member -> found.family().isLeader(member.getId())
            )
            .containsExactlyInAnyOrder(
                tuple(leaderId, "콩이 누나", ProfileIcon.ICON_1, true),
                tuple(memberId, "콩이 형", ProfileIcon.ICON_2, false)
            );
    }

    @Covers("59:AC-3")
    @Test
    void 구성원이_아닌_회원이_구성원_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        Family family = createFamily(saveMember());
        Long outsiderId = saveMember();

        assertRejectedAsNotFound(outsiderId, family.getId());
    }

    private void assertRejectedAsNotFound(Long memberId, Long familyId) {
        assertThatThrownBy(() -> familyService.findMembers(memberId, familyId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private Family createFamily(Long leaderId) {
        return familyService.createFamily(leaderId, NewFamily.from("우리 가족"));
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private Long saveMember(String nickname, ProfileIcon profileIcon) {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .profileIcon(profileIcon)
                .create()
        ).getId();
    }

}
