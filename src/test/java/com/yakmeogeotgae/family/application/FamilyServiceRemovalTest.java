package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.input.CheckInviteCode;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceRemovalTest {

    private final FamilyManager familyManager;
    private final FamilyService familyService;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("62:AC-1")
    @Test
    void 가족장이_구성원을_내보내면_그_회원은_구성원_목록과_내_가족_목록에서_빠지고_구성원_목록을_보지_못한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        familyService.removeMember(leaderId, familyId, memberId);

        assertThat(familyService.findMembers(leaderId, familyId).members()).extracting(Member::getId)
            .containsExactly(leaderId);
        assertThat(familyService.findFamilies(memberId)).isEmpty();
        assertRejected(() -> familyService.findMembers(memberId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"62:AC-4", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_내보내면_권한이_없다고_거절하고_구성원은_그대로다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var targetId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        FamilyMemberRows.insert(jdbcTemplate, familyId, targetId);

        assertRejected(
            () -> familyService.removeMember(memberId, familyId, targetId),
            ErrorCode.DEFAULT_FORBIDDEN
        );
        assertThat(familyMemberRepository.findAll()).hasSize(3)
            .allMatch(FamilyMember::isActive)
            .noneMatch(FamilyMember::isBanned);
    }

    @Covers({"62:AC-6", "R-FAMILY-3"})
    @Test
    void 내보내진_회원이_그_가족의_코드를_확인하면_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyService.removeMember(leaderId, familyId, memberId);
        var code = familyService.issueInviteCode(leaderId, familyId).getCode();

        assertRejected(
            () -> familyService.findInvitedFamily(memberId, CheckInviteCode.from(code)),
            ErrorCode.FAMILY_BANNED
        );
    }

    @Covers("62:AC-8")
    @Test
    void 가족장이_내보낸_사람_목록을_보면_내보낸_회원이_보이고_탈퇴한_회원은_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(leaderId, familyId);
        var withdrawnId = saveRemovedMember(leaderId, familyId);
        withdraw(withdrawnId);

        var banned = familyService.findBannedMembers(leaderId, familyId);

        assertThat(banned).extracting(Member::getId)
            .containsExactly(removedId);
    }

    @Covers("62:AC-9")
    @Test
    void 가족장이_차단을_풀면_그_회원은_내보낸_사람_목록에_없고_구성원이_아니다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(leaderId, familyId);

        familyService.unbanMember(leaderId, familyId, removedId);

        assertThat(familyService.findBannedMembers(leaderId, familyId)).isEmpty();
        assertThat(familyService.findMembers(leaderId, familyId).members()).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    @Covers({"62:AC-4", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_내보낸_사람_목록을_보면_권한이_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(() -> familyService.findBannedMembers(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    @Covers({"62:AC-4", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_차단을_풀면_권한이_없다고_거절하고_차단은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(leaderId, familyId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(
            () -> familyService.unbanMember(memberId, familyId, removedId),
            ErrorCode.DEFAULT_FORBIDDEN
        );
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isBanned)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    /** 가족의 구성원이었다가 가족장이 내보낸 회원을 만든다. */
    private Long saveRemovedMember(Long leaderId, Long familyId) {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyService.removeMember(leaderId, familyId, memberId);

        return memberId;
    }

    private void withdraw(Long memberId) {
        var member = memberRepository.findById(memberId).orElseThrow();
        member.delete(LocalDateTime.now());
        memberRepository.saveAndFlush(member);
    }

}
