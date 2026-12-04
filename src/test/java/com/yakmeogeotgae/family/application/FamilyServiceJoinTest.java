package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import com.yakmeogeotgae.family.application.dto.JoinFamily;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.InviteAttemptLimitFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.InviteAttemptLimitRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceJoinTest {

    private final FamilyService familyService;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final InviteAttemptLimitRepository inviteAttemptLimitRepository;

    @Covers("61:AC-1")
    @Test
    void 구성원이_아닌_회원이_코드를_확인하면_참여하지_않은_가족을_받고_구성원이_되지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);

        var invited = familyService.findInvitedFamily(saveMember(), CheckInviteCode.from(code));

        assertThat(invited.family().getId()).isEqualTo(familyId);
        assertThat(invited.family().getName().value()).isEqualTo("우리 가족");
        assertThat(invited.joined()).isFalse();
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers({"61:AC-5", "61:AC-6"})
    @Test
    void 같은_코드로_두_회원이_차례로_참여하면_두_회원_모두_구성원이_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var first = saveMember();
        var second = saveMember();

        var joined = familyService.joinFamily(first, JoinFamily.of(familyId, code));
        familyService.joinFamily(second, JoinFamily.of(familyId, code));

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(joined.isLeader(first)).isFalse();
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, first, second);
    }

    @Covers({"61:AC-8", "64:AC-7"})
    @Test
    void 그_가족의_코드가_아닌_코드로_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var otherLeaderId = saveMember();
        var otherCode = issueCode(otherLeaderId, createFamily(otherLeaderId));
        var memberId = saveMember();

        assertNotFound(() -> familyService.joinFamily(memberId, JoinFamily.of(familyId, otherCode)));
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, otherLeaderId);
    }

    @Covers({"63:AC-2", "63:AC-5"})
    @Test
    void 걸린_회원이_쓸_수_있는_코드를_확인하면_거절한다() {
        var leaderId = saveMember();
        var code = issueCode(leaderId, createFamily(leaderId));
        var memberId = saveMember();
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
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var memberId = saveMember();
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
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var memberId = saveMember();
        familyService.joinFamily(memberId, JoinFamily.of(familyId, code));
        familyService.removeMember(leaderId, familyId, memberId);
        var joinedFamilyId = createFamily(memberId);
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

    private void assertNotFound(ThrowingCallable call) {
        assertRejected(call, ErrorCode.DEFAULT_NOT_FOUND);
    }

    private void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
            );
    }

    private String wrongCodeOf(String code) {
        return code.startsWith("A")
            ? "B" + code.substring(1)
            : "A" + code.substring(1);
    }

    private void saveFailedAttempts(Long memberId, int count) {
        inviteAttemptLimitRepository.saveAndFlush(
            InviteAttemptLimitFixture.inviteAttemptLimit()
                .memberId(memberId)
                .failedAttempts(count, LocalDateTime.now().minusMinutes(1))
                .create()
        );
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

    private Long createFamily(Long leaderId) {
        return familyService.createFamily(leaderId, NewFamily.from("우리 가족")).getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
