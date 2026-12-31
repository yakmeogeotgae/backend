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
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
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

    @Test
    void 회원이_속한_가족을_모두_찾고_속하지_않았거나_내보내졌거나_삭제한_가족은_찾지_않는다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var mine = saveFamily(memberId);
        var joined = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        FamilyMemberRows.insert(jdbcTemplate, joined.getId(), memberId);
        saveFamily(MemberFixture.saveMember(memberRepository).getId());
        saveRemovedMember(saveFamily(MemberFixture.saveMember(memberRepository).getId()).getId(), memberId);
        var deleted = saveFamily(memberId);
        deleted.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(deleted);

        var families = familyReader.findJoinedBy(memberId);

        assertThat(families).extracting(Family::getId, family -> family.isLeader(memberId))
            .containsExactlyInAnyOrder(tuple(mine.getId(), true), tuple(joined.getId(), false));
    }

    @Test
    void 가족장이_아닌_구성원도_자기_가족을_찾고_구성원이_아니거나_내보내진_회원이나_삭제된_가족이면_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = saveFamily(leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var strangerId = MemberFixture.saveMember(memberRepository).getId();
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        saveRemovedMember(familyId, removedId);
        var deletedFamily = saveFamily(memberId);
        deletedFamily.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(deletedFamily);

        assertThat(familyReader.findByMember(familyId, memberId).getId()).isEqualTo(familyId);
        for (Long outsiderId : List.of(strangerId, removedId)) {
            assertRejected(() -> familyReader.findByMember(familyId, outsiderId), ErrorCode.DEFAULT_NOT_FOUND);
        }
        assertRejected(
            () -> familyReader.findByMember(deletedFamily.getId(), memberId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    @Test
    void 가족장은_관리할_가족을_찾고_가족장이_아닌_구성원은_권한이_없다고_구성원이_아닌_회원은_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = saveFamily(leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var strangerId = MemberFixture.saveMember(memberRepository).getId();

        assertThat(familyReader.findByLeader(familyId, leaderId).getId()).isEqualTo(familyId);
        assertRejected(() -> familyReader.findByLeader(familyId, memberId), ErrorCode.DEFAULT_FORBIDDEN);
        assertRejected(() -> familyReader.findByLeader(familyId, strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 회원의_확인하지_않은_안내가_있는_가족만_찾고_차단이_풀린_가족과_삭제한_가족도_찾는다() {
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
        Family deleted = saveFamily(MemberFixture.saveMember(memberRepository).getId());
        saveRemovedMember(deleted.getId(), memberId);
        deleted.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(deleted);
        saveRemovedMember(
            saveFamily(MemberFixture.saveMember(memberRepository).getId()).getId(),
            MemberFixture.saveMember(memberRepository).getId()
        );

        List<Family> families = familyReader.findWithRemovalNotice(memberId);

        assertThat(families).extracting(Family::getId)
            .containsExactlyInAnyOrder(removedFrom.getId(), unbannedFrom.getId(), deleted.getId());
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
