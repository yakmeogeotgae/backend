package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyMemberReaderTest {

    private final FamilyMemberReader familyMemberReader;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"59:AC-1", "59:AC-2", "187:AC-2"})
    @Test
    void 구성원을_찾으면_그_가족의_구성원인_회원만_있고_내보낸_회원과_다른_가족의_회원은_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(leaderId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        saveRemovedMember(family.getId(), MemberFixture.saveMember(memberRepository).getId());
        saveFamily(MemberFixture.saveMember(memberRepository).getId());

        var members = familyMemberReader.findMembers(family.getId());

        assertThat(members).extracting(Member::getId)
            .containsExactlyInAnyOrder(leaderId, memberId);
    }

    @Covers("59:AC-2")
    @Test
    void 구성원_기록이_남아_있는_탈퇴한_회원은_구성원을_찾을_때_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(leaderId);
        var withdrawn = MemberFixture.saveMember(memberRepository);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), withdrawn.getId());
        withdrawn.withdraw(LocalDateTime.now());
        memberRepository.saveAndFlush(withdrawn);

        var members = familyMemberReader.findMembers(family.getId());

        assertThat(members).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    @Test
    void 구성원의_id를_찾으면_그_가족의_구성원인_회원만_있고_내보낸_회원과_탈퇴한_회원과_다른_가족의_회원은_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(leaderId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        saveRemovedMember(family.getId(), MemberFixture.saveMember(memberRepository).getId());
        var withdrawn = MemberFixture.saveMember(memberRepository);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), withdrawn.getId());
        withdrawn.withdraw(LocalDateTime.now());
        memberRepository.saveAndFlush(withdrawn);
        saveFamily(MemberFixture.saveMember(memberRepository).getId());

        var memberIds = familyMemberReader.findMemberIds(family.getId());

        assertThat(memberIds).containsExactlyInAnyOrder(leaderId, memberId);
    }

    @Covers({"62:AC-8", "187:AC-3"})
    @Test
    void 차단된_회원을_찾으면_그_가족에서_차단된_회원만_있고_탈퇴했거나_차단이_풀렸거나_다른_가족에서_차단된_회원은_없다() {
        Long leaderId = MemberFixture.saveMember(memberRepository).getId();
        Family family = saveFamily(leaderId);
        Long bannedId = MemberFixture.saveMember(memberRepository).getId();
        saveRemovedMember(family.getId(), bannedId);
        Member withdrawn = MemberFixture.saveMember(memberRepository);
        saveRemovedMember(family.getId(), withdrawn.getId());
        withdrawn.withdraw(LocalDateTime.now());
        memberRepository.saveAndFlush(withdrawn);
        Long unbannedId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMember unbanned = saveRemovedMember(family.getId(), unbannedId);
        unbanned.unban();
        familyMemberRepository.saveAndFlush(unbanned);
        saveRemovedMember(
            saveFamily(MemberFixture.saveMember(memberRepository).getId()).getId(),
            MemberFixture.saveMember(memberRepository).getId()
        );

        List<Member> members = familyMemberReader.findBannedMembers(family.getId(), leaderId);

        assertThat(members).extracting(Member::getId)
            .containsExactly(bannedId);
    }

    @Covers("59:AC-1")
    @Test
    void 가족장이_구성원_목록을_요청하면_구성원마다_닉네임과_프로필_아이콘과_가족장인지를_본다() {
        Long leaderId = saveMember("콩이 누나", ProfileIcon.ICON_1);
        Long memberId = saveMember("콩이 형", ProfileIcon.ICON_2);
        Family family = saveFamily(leaderId);
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        FamilyWithMembers found = familyMemberReader.findWithMembers(family.getId(), leaderId);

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
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(
            () -> familyMemberReader.findWithMembers(family.getId(), outsiderId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    @Covers("61:AC-2")
    @Test
    void 구성원인_회원은_초대를_확인할_때_구성원이다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        InvitedFamily invited = familyMemberReader.findInvitedFamily(family.getId(), memberId);

        assertThat(invited.joined()).isTrue();
    }

    @Covers("62:AC-11")
    @Test
    void 차단이_풀린_회원은_초대를_확인할_때_구성원이_아니다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMember familyMember = saveRemovedMember(family.getId(), memberId);
        familyMember.unban();
        familyMemberRepository.saveAndFlush(familyMember);

        InvitedFamily invited = familyMemberReader.findInvitedFamily(family.getId(), memberId);

        assertThat(invited.joined()).isFalse();
    }

    private Long saveMember(String nickname, ProfileIcon profileIcon) {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .profileIcon(profileIcon)
                .create()
        ).getId();
    }

    private FamilyMember saveRemovedMember(Long familyId, Long memberId) {
        FamilyMember familyMember = FamilyMember.join(familyId, memberId);
        familyMember.remove(LocalDateTime.now());

        return familyMemberRepository.saveAndFlush(familyMember);
    }

    private Family saveFamily(Long leaderId) {
        Family family = familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        );
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), leaderId);

        return family;
    }

}
