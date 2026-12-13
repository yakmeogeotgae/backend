package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.domain.FailedAttempt;
import com.yakmeogeotgae.family.infrastructure.FailedAttemptRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class InviteAttemptLimitManagerTest {

    private final InviteAttemptLimitManager inviteAttemptLimitManager;
    private final FailedAttemptRepository failedAttemptRepository;
    private final MemberRepository memberRepository;

    @Covers("141:AC-1")
    @Test
    void 다시_틀리게_입력하면_10분이_지난_틀린_입력은_삭제_상태로_남고_새_틀린_입력이_더해진다() {
        var memberId = saveMember();
        var now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        inviteAttemptLimitManager.recordFailedAttempt(memberId, now.minusMinutes(10));

        inviteAttemptLimitManager.recordFailedAttempt(memberId, now);

        assertThat(failedAttemptRepository.findAll())
            .extracting(FailedAttempt::getFailedAt, FailedAttempt::getStatus)
            .containsExactlyInAnyOrder(
                tuple(now.minusMinutes(10), EntityStatus.DELETED),
                tuple(now, EntityStatus.ACTIVE)
            );
    }

    @Covers("R-FAMILY-11")
    @Test
    void 다른_회원의_틀린_입력은_세지_않는다() {
        var otherMemberId = saveMember();
        var now = LocalDateTime.now();

        for (int i = 0; i < 4; i++) {
            inviteAttemptLimitManager.recordFailedAttempt(otherMemberId, now);
        }

        var limit = inviteAttemptLimitManager.recordFailedAttempt(saveMember(), now);

        assertThatCode(() -> limit.validateAllowed(now)).doesNotThrowAnyException();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
