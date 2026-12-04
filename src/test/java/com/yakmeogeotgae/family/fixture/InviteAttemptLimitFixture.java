package com.yakmeogeotgae.family.fixture;

import com.yakmeogeotgae.family.domain.InviteAttemptLimit;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class InviteAttemptLimitFixture {

    private Long memberId = 1L;
    private final List<LocalDateTime> failedAttemptTimes = new ArrayList<>();

    private InviteAttemptLimitFixture() {
    }

    public static InviteAttemptLimitFixture inviteAttemptLimit() {
        return new InviteAttemptLimitFixture();
    }

    public InviteAttemptLimitFixture memberId(Long memberId) {
        this.memberId = memberId;
        return this;
    }

    /** 같은 시각에 {@code count}번 틀리게 입력한 것을 더한다. */
    public InviteAttemptLimitFixture failedAttempts(int count, LocalDateTime failedAt) {
        for (int i = 0; i < count; i++) {
            failedAttemptTimes.add(failedAt);
        }
        return this;
    }

    public InviteAttemptLimit create() {
        InviteAttemptLimit limit = InviteAttemptLimit.of(memberId);
        failedAttemptTimes.forEach(limit::recordFailedAttempt);
        return limit;
    }

}
