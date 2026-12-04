package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceMemberListTest {

    private final FamilyService familyService;
    private final FamilyRepository familyRepository;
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

    @Covers("59:AC-1")
    @Test
    void 가족장이_아닌_구성원이_구성원_목록을_요청해도_같은_목록을_본다() {
        Long leaderId = saveMember("콩이 누나", ProfileIcon.ICON_1);
        Long memberId = saveMember("콩이 형", ProfileIcon.ICON_2);
        Family family = createFamily(leaderId);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        FamilyWithMembers found = familyService.findMembers(memberId, family.getId());

        assertThat(found.members())
            .extracting(Member::getId, member -> found.family().isLeader(member.getId()))
            .containsExactlyInAnyOrder(tuple(leaderId, true), tuple(memberId, false));
    }

    @Covers("59:AC-1")
    @Test
    void 구성원이_닉네임과_프로필_아이콘을_바꾸면_목록에_바꾼_값이_보인다() {
        Long leaderId = saveMember("콩이 누나", ProfileIcon.ICON_1);
        Family family = createFamily(leaderId);
        Member leader = memberRepository.findById(leaderId).orElseThrow();
        leader.changeNickname(new Nickname("콩이 엄마"));
        leader.changeProfileIcon(ProfileIcon.ICON_3);
        memberRepository.saveAndFlush(leader);

        FamilyWithMembers found = familyService.findMembers(leaderId, family.getId());

        assertThat(found.members())
            .extracting(member -> member.getNickname().value(), Member::getProfileIcon)
            .containsExactly(tuple("콩이 엄마", ProfileIcon.ICON_3));
    }

    @Covers("59:AC-2")
    @Test
    void 다른_가족에만_속한_회원은_목록에_없다() {
        Long leaderId = saveMember();
        Family family = createFamily(leaderId);
        createFamily(saveMember());

        FamilyWithMembers found = familyService.findMembers(leaderId, family.getId());

        assertThat(found.members()).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    @Covers("59:AC-2")
    @Test
    void 구성원_기록이_삭제된_회원은_목록에_없다() {
        Long leaderId = saveMember();
        Long removedId = saveMember();
        Family family = createFamily(leaderId);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), removedId);
        FamilyMemberRows.delete(jdbcTemplate, family.getId(), removedId);

        FamilyWithMembers found = familyService.findMembers(leaderId, family.getId());

        assertThat(found.members()).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    @Covers("59:AC-2")
    @Test
    void 구성원_기록이_남아_있는_탈퇴한_회원은_목록에_없다() {
        Long leaderId = saveMember();
        Long withdrawnId = saveMember();
        Family family = createFamily(leaderId);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), withdrawnId);
        Member withdrawn = memberRepository.findById(withdrawnId).orElseThrow();
        withdrawn.withdraw(LocalDateTime.of(2026, 12, 4, 9, 0));
        memberRepository.saveAndFlush(withdrawn);

        FamilyWithMembers found = familyService.findMembers(leaderId, family.getId());

        assertThat(found.members()).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    @Covers("59:AC-3")
    @Test
    void 구성원이_아닌_회원이_구성원_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        Family family = createFamily(saveMember());
        Long outsiderId = saveMember();

        assertRejectedAsNotFound(outsiderId, family.getId());
    }

    @Covers("59:AC-3")
    @Test
    void 구성원_기록이_삭제된_회원이_구성원_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        Family family = createFamily(saveMember());
        Long removedId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), removedId);
        FamilyMemberRows.delete(jdbcTemplate, family.getId(), removedId);

        assertRejectedAsNotFound(removedId, family.getId());
    }

    @Covers("59:AC-3")
    @Test
    void 없는_가족의_구성원_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        assertRejectedAsNotFound(saveMember(), 9999L);
    }

    @Covers("59:AC-3")
    @Test
    void 삭제된_가족의_구성원_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        Long leaderId = saveMember();
        Family family = createFamily(leaderId);
        family.delete(LocalDateTime.of(2026, 12, 4, 9, 0));
        familyRepository.saveAndFlush(family);

        assertRejectedAsNotFound(leaderId, family.getId());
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
