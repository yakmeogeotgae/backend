package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.dto.command.JoinFamily;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.InviteAttemptLimitManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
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
class FamilyMemberServiceJoinTest {

    private final FamilyManager familyManager;
    private final FamilyMemberService familyMemberService;
    private final InviteCodeService inviteCodeService;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final InviteAttemptLimitManager inviteAttemptLimitManager;

    @Covers({"61:AC-5", "61:AC-6"})
    @Test
    void 같은_코드로_두_회원이_차례로_참여하면_두_회원_모두_구성원이_된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = issueCode(leaderId, familyId);
        var first = MemberFixture.saveMember(memberRepository).getId();
        var second = MemberFixture.saveMember(memberRepository).getId();

        var joined = familyMemberService.joinFamily(first, JoinFamily.of(familyId, code));
        familyMemberService.joinFamily(second, JoinFamily.of(familyId, code));

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(joined.isLeader(first)).isFalse();
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, first, second);
    }

    @Covers("63:AC-10")
    @Test
    void 네_번_틀린_회원이_차단한_가족과_이미_참여한_가족의_코드를_입력하면_세지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = issueCode(leaderId, familyId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        familyMemberService.joinFamily(memberId, JoinFamily.of(familyId, code));
        familyMemberService.removeMember(leaderId, familyId, memberId);
        var joinedFamilyId = FamilyFixture.createFamily(familyManager, memberId).getId();
        var joinedCode = issueCode(memberId, joinedFamilyId);
        saveFailedAttempts(memberId, 4);

        assertRejected(
            () -> familyMemberService.joinFamily(memberId, JoinFamily.of(familyId, code)),
            ErrorCode.FAMILY_BANNED
        );
        familyMemberService.joinFamily(memberId, JoinFamily.of(joinedFamilyId, joinedCode));
        var invited = inviteCodeService.findInvitedFamily(memberId, CheckInviteCode.from(joinedCode));

        assertThat(invited.joined()).isTrue();
    }

    private void saveFailedAttempts(Long memberId, int count) {
        var failedAt = LocalDateTime.now().minusMinutes(1);

        for (int i = 0; i < count; i++) {
            inviteAttemptLimitManager.recordFailedAttempt(memberId, failedAt);
        }
    }

    private String issueCode(Long leaderId, Long familyId) {
        return inviteCodeService.issueInviteCode(leaderId, familyId).getCode();
    }

    private List<Long> findMemberIds() {
        return familyMemberRepository.findAll()
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

}
