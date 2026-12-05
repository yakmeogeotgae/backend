package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteAttemptLimitFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteAttemptLimitRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeVerifierTest {

    private static final String CODE = "A1B2C3";
    private static final String WRONG_CODE = "Z9Z9Z9";

    private final InviteCodeVerifier inviteCodeVerifier;
    private final InviteAttemptLimitRepository inviteAttemptLimitRepository;
    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers({"63:AC-1", "63:AC-8", "63:AC-9"})
    @Test
    void 확인과_참여의_틀린_입력은_네_번까지_찾을_수_없다고_거절하고_합쳐_다섯_번째에_걸린다() {
        var familyId = saveFamilyWithCode();
        var memberId = saveMember();

        assertRejected(() -> inviteCodeVerifier.verify(memberId, WRONG_CODE), ErrorCode.DEFAULT_NOT_FOUND);
        assertRejected(() -> inviteCodeVerifier.verify(memberId, WRONG_CODE), ErrorCode.DEFAULT_NOT_FOUND);
        assertRejected(
            () -> inviteCodeVerifier.verifyForJoin(memberId, familyId, WRONG_CODE),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(
            () -> inviteCodeVerifier.verifyForJoin(memberId, familyId, WRONG_CODE),
            ErrorCode.DEFAULT_NOT_FOUND
        );

        assertRejected(
            () -> inviteCodeVerifier.verifyForJoin(memberId, familyId, WRONG_CODE),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
    }

    @Covers("63:AC-2")
    @Test
    void 다섯_번째_틀린_입력은_거절해도_남아_다음_입력이_걸린다() {
        saveFamilyWithCode();
        var memberId = saveMember();
        saveFailedAttempts(memberId, 4, LocalDateTime.now().minusMinutes(1));

        assertRejected(
            () -> inviteCodeVerifier.verify(memberId, WRONG_CODE),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
        assertRejected(
            () -> inviteCodeVerifier.verify(memberId, CODE),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
    }

    @Covers("63:AC-5")
    @Test
    void 걸린_회원은_틀린_코드와_쓸_수_있는_코드_모두_거절되고_풀리는_시각은_그대로다() {
        saveFamilyWithCode();
        var memberId = saveMember();
        var blockedAt = LocalDateTime.now()
            .minusMinutes(3)
            .truncatedTo(ChronoUnit.SECONDS);
        saveFailedAttempts(memberId, 5, blockedAt);

        assertBlockedUntil(() -> inviteCodeVerifier.verify(memberId, WRONG_CODE), blockedAt.plusMinutes(10));
        assertBlockedUntil(() -> inviteCodeVerifier.verify(memberId, CODE), blockedAt.plusMinutes(10));
    }

    @Covers("63:AC-11")
    @Test
    void 네_번_틀린_회원의_맞는_입력은_성공하고_틀린_횟수는_지워지지_않는다() {
        var familyId = saveFamilyWithCode();
        var memberId = saveMember();
        saveFailedAttempts(memberId, 4, LocalDateTime.now().minusMinutes(1));

        var verified = inviteCodeVerifier.verify(memberId, CODE);

        assertThat(verified.getFamilyId()).isEqualTo(familyId);
        assertRejected(
            () -> inviteCodeVerifier.verify(memberId, WRONG_CODE),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
    }

    @Covers("63:AC-12")
    @Test
    void 한_회원이_걸려_있어도_다른_회원의_입력은_성공한다() {
        var familyId = saveFamilyWithCode();
        saveFailedAttempts(saveMember(), 5, LocalDateTime.now().minusMinutes(1));

        var verified = inviteCodeVerifier.verify(saveMember(), CODE);

        assertThat(verified.getFamilyId()).isEqualTo(familyId);
    }

    private void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
            );
    }

    private void assertBlockedUntil(ThrowingCallable call, LocalDateTime blockedUntil) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getData()).isEqualTo(Map.of("blockedUntil", blockedUntil))
            );
    }

    private void saveFailedAttempts(Long memberId, int count, LocalDateTime failedAt) {
        inviteAttemptLimitRepository.saveAndFlush(
            InviteAttemptLimitFixture.inviteAttemptLimit()
                .memberId(memberId)
                .failedAttempts(count, failedAt)
                .create()
        );
    }

    private Long saveFamilyWithCode() {
        var familyId = familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(saveMember())
                .create()
        ).getId();

        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code(CODE)
                .create()
        );

        return familyId;
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
