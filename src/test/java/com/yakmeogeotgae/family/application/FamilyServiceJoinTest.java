package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.InviteAttemptLimitManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.input.CheckInviteCode;
import com.yakmeogeotgae.family.input.JoinFamily;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceJoinTest {

    private final FamilyManager familyManager;
    private final FamilyService familyService;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final InviteAttemptLimitManager inviteAttemptLimitManager;

    @Covers("61:AC-1")
    @Test
    void 구성원이_아닌_회원이_코드를_확인하면_참여하지_않은_가족을_받고_구성원이_되지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = FamilyFixture.createFamily(familyManager, leaderId);
        var familyId = family.getId();
        var code = issueCode(leaderId, familyId);

        var invited = familyService
            .findInvitedFamily(MemberFixture.saveMember(memberRepository).getId(), CheckInviteCode.from(code));

        assertThat(invited.family().getId()).isEqualTo(familyId);
        assertThat(invited.family().getName()).isEqualTo(family.getName());
        assertThat(invited.joined()).isFalse();
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers({"61:AC-5", "61:AC-6"})
    @Test
    void 같은_코드로_두_회원이_차례로_참여하면_두_회원_모두_구성원이_된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = issueCode(leaderId, familyId);
        var first = MemberFixture.saveMember(memberRepository).getId();
        var second = MemberFixture.saveMember(memberRepository).getId();

        var joined = familyService.joinFamily(first, JoinFamily.of(familyId, code));
        familyService.joinFamily(second, JoinFamily.of(familyId, code));

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(joined.isLeader(first)).isFalse();
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, first, second);
    }

    @Covers({"61:AC-8", "64:AC-7"})
    @Test
    void 그_가족의_코드가_아닌_코드로_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var otherLeaderId = MemberFixture.saveMember(memberRepository).getId();
        var otherCode = issueCode(otherLeaderId, FamilyFixture.createFamily(familyManager, otherLeaderId).getId());
        var memberId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(
            () -> familyService.joinFamily(memberId, JoinFamily.of(familyId, otherCode)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, otherLeaderId);
    }

    @Covers({"63:AC-2", "63:AC-5"})
    @Test
    void 걸린_회원이_쓸_수_있는_코드를_확인하면_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var code = issueCode(leaderId, FamilyFixture.createFamily(familyManager, leaderId).getId());
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveFailedAttempts(memberId, 4);

        assertRejected(
            () -> familyService.findInvitedFamily(memberId, CheckInviteCode.from(wrongCodeOf(code))),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
        assertRejected(
            () -> familyService.findInvitedFamily(memberId, CheckInviteCode.from(code)),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
    }

    @Covers({"63:AC-2", "63:AC-5"})
    @Test
    void 걸린_회원이_쓸_수_있는_코드로_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = issueCode(leaderId, familyId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveFailedAttempts(memberId, 4);

        assertRejected(
            () -> familyService.joinFamily(memberId, JoinFamily.of(familyId, wrongCodeOf(code))),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
        assertRejected(
            () -> familyService.joinFamily(memberId, JoinFamily.of(familyId, code)),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers("63:AC-10")
    @Test
    void 네_번_틀린_회원이_차단한_가족과_이미_참여한_가족의_코드를_입력하면_세지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = issueCode(leaderId, familyId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        familyService.joinFamily(memberId, JoinFamily.of(familyId, code));
        familyService.removeMember(leaderId, familyId, memberId);
        var joinedFamilyId = FamilyFixture.createFamily(familyManager, memberId).getId();
        var joinedCode = issueCode(memberId, joinedFamilyId);
        saveFailedAttempts(memberId, 4);

        assertRejected(
            () -> familyService.joinFamily(memberId, JoinFamily.of(familyId, code)),
            ErrorCode.FAMILY_BANNED
        );
        familyService.joinFamily(memberId, JoinFamily.of(joinedFamilyId, joinedCode));
        var invited = familyService.findInvitedFamily(memberId, CheckInviteCode.from(joinedCode));

        assertThat(invited.joined()).isTrue();
    }

    private String wrongCodeOf(String code) {
        return code.startsWith("A")
            ? "B" + code.substring(1)
            : "A" + code.substring(1);
    }

    private void saveFailedAttempts(Long memberId, int count) {
        var failedAt = LocalDateTime.now().minusMinutes(1);

        for (int i = 0; i < count; i++) {
            inviteAttemptLimitManager.recordFailedAttempt(memberId, failedAt);
        }
    }

    private String issueCode(Long leaderId, Long familyId) {
        return familyService.issueInviteCode(leaderId, familyId).getCode();
    }

    private List<Long> findMemberIds() {
        return familyMemberRepository.findAll()
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

}
