package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.domain.Member;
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
class FamilyReaderTest {

    private final FamilyReader familyReader;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"58:AC-7", "58:AC-8", "58:AC-9", "58:AC-10"})
    @Test
    void 회원이_속한_가족을_모두_찾고_속하지_않은_가족은_찾지_않는다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var mine = saveFamily(memberId);
        var joined = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        FamilyMemberRows.insert(jdbcTemplate, joined.getId(), memberId);
        saveFamily(MemberFixture.saveMember(memberRepository).getId());

        var families = familyReader.findJoinedBy(memberId);

        assertThat(families).extracting(Family::getId, family -> family.isLeader(memberId))
            .containsExactlyInAnyOrder(tuple(mine.getId(), true), tuple(joined.getId(), false));
    }

    @Covers("59:AC-1")
    @Test
    void 가족장이_아닌_구성원도_자기_가족을_찾는다() {
        var family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        var found = familyReader.findByMember(family.getId(), memberId);

        assertThat(found.getId()).isEqualTo(family.getId());
    }

    @Covers({"59:AC-3", "108:AC-8", "109:AC-9", "128:AC-3"})
    @Test
    void 구성원이_아닌_회원은_가족을_찾을_수_없다고_거절한다() {
        var family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        var strangerId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(() -> familyReader.findByMember(family.getId(), strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 내보내진_회원은_가족을_찾을_수_없다고_거절한다() {
        var family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        saveRemovedMember(family.getId(), removedId);

        assertRejected(() -> familyReader.findByMember(family.getId(), removedId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 삭제된_가족은_구성원도_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(leaderId);
        family.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(family);

        assertRejected(() -> familyReader.findByMember(family.getId(), leaderId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"59:AC-1", "59:AC-2", "187:AC-2"})
    @Test
    void 구성원을_찾으면_그_가족의_구성원인_회원만_있고_내보낸_회원과_다른_가족의_회원은_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(leaderId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        saveRemovedMember(family.getId(), MemberFixture.saveMember(memberRepository).getId());
        saveFamily(MemberFixture.saveMember(memberRepository).getId());

        var members = familyReader.findMembers(family.getId());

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

        var members = familyReader.findMembers(family.getId());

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

        var memberIds = familyReader.findMemberIds(family.getId());

        assertThat(memberIds).containsExactlyInAnyOrder(leaderId, memberId);
    }

    @Covers({"60:AC-6", "R-FAMILY-8", "108:AC-6", "109:AC-5", "130:AC-4"})
    @Test
    void 가족장이_아닌_구성원이_관리할_가족을_찾으면_권한이_없다고_거절한다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        assertRejected(() -> familyReader.findByLeader(family.getId(), memberId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    @Covers({"60:AC-7", "64:AC-4", "108:AC-8", "109:AC-9", "130:AC-5"})
    @Test
    void 구성원이_아닌_회원이_관리할_가족을_찾으면_가족을_찾을_수_없다고_거절한다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long strangerId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(() -> familyReader.findByLeader(family.getId(), strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("62:AC-5")
    @Test
    void 내보내진_회원이_관리할_가족을_찾으면_가족을_찾을_수_없다고_거절한다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long removedId = MemberFixture.saveMember(memberRepository).getId();
        saveRemovedMember(family.getId(), removedId);

        assertRejected(() -> familyReader.findByLeader(family.getId(), removedId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"62:AC-5", "64:AC-4", "108:AC-8", "109:AC-9", "130:AC-5"})
    @Test
    void 삭제된_가족을_관리할_가족으로_찾으면_가족을_찾을_수_없다고_거절한다() {
        Long leaderId = MemberFixture.saveMember(memberRepository).getId();
        Family family = saveFamily(leaderId);
        family.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(family);

        assertRejected(() -> familyReader.findByLeader(family.getId(), leaderId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("61:AC-2")
    @Test
    void 구성원인_회원은_초대를_확인할_때_구성원이다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        boolean joined = familyReader.existsMemberForInvite(family.getId(), memberId);

        assertThat(joined).isTrue();
    }

    @Covers("62:AC-11")
    @Test
    void 차단이_풀린_회원은_초대를_확인할_때_구성원이_아니다() {
        Family family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMember familyMember = saveRemovedMember(family.getId(), memberId);
        familyMember.unban();
        familyMemberRepository.saveAndFlush(familyMember);

        boolean joined = familyReader.existsMemberForInvite(family.getId(), memberId);

        assertThat(joined).isFalse();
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

        List<Member> members = familyReader.findBannedMembers(family.getId(), leaderId);

        assertThat(members).extracting(Member::getId)
            .containsExactly(bannedId);
    }

    @Covers({"62:AC-12", "62:AC-13", "62:AC-14"})
    @Test
    void 회원의_확인하지_않은_안내가_있는_가족만_찾고_차단이_풀린_가족도_찾는다() {
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        Family removedFrom = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        saveRemovedMember(removedFrom.getId(), memberId);
        Family unbannedFrom = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        FamilyMember unbanned = saveRemovedMember(unbannedFrom.getId(), memberId);
        unbanned.unban();
        familyMemberRepository.saveAndFlush(unbanned);
        Family confirmed = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        FamilyMember confirmedMember = saveRemovedMember(confirmed.getId(), memberId);
        confirmedMember.confirmRemovalNotice();
        familyMemberRepository.saveAndFlush(confirmedMember);
        saveFamily(memberId);
        saveRemovedMember(
            saveFamily(MemberFixture.saveMember(memberRepository).getId()).getId(),
            MemberFixture.saveMember(memberRepository).getId()
        );

        List<Family> families = familyReader.findWithRemovalNotice(memberId);

        assertThat(families).extracting(Family::getId)
            .containsExactlyInAnyOrder(removedFrom.getId(), unbannedFrom.getId());
    }

    @Covers({"64:AC-8", "R-FAMILY-10"})
    @Test
    void 삭제한_가족의_확인하지_않은_안내도_찾는다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var family = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        saveRemovedMember(family.getId(), memberId);
        family.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(family);

        var families = familyReader.findWithRemovalNotice(memberId);

        assertThat(families).extracting(Family::getId)
            .containsExactly(family.getId());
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
