package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class InviteAttemptLimit extends BaseEntity {

    private static final int FAILED_ATTEMPT_LIMIT = 5;
    private static final Duration BLOCK_PERIOD = Duration.ofMinutes(10);

    @Column(nullable = false, unique = true)
    private Long memberId;

    /** 제한에 걸린 적이 없으면 null이다. */
    private LocalDateTime blockedUntil;

    public static InviteAttemptLimit create(Long memberId) {
        InviteAttemptLimit limit = new InviteAttemptLimit();

        limit.memberId = requireNonNull(memberId, "memberId");

        return limit;
    }

    /** 이번 틀린 입력의 저장은 부르는 쪽이 한다. */
    public void recordFailedAttempt(List<FailedAttempt> previousAttempts, LocalDateTime now) {
        requireNonNull(now, "now");

        previousAttempts.stream()
            .filter(attempt -> attempt.isOutOfCountingPeriod(now))
            .forEach(attempt -> attempt.delete(now));

        long countedAttempts = previousAttempts.stream()
            .filter(attempt -> !attempt.isOutOfCountingPeriod(now))
            .count() + 1;

        if (countedAttempts >= FAILED_ATTEMPT_LIMIT) {
            blockedUntil = now.plus(BLOCK_PERIOD);
        }
    }

    public void validateAllowed(LocalDateTime now) {
        if (blockedUntil != null && now.isBefore(blockedUntil)) {
            throw CustomException.withData(
                ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED,
                Map.of("blockedUntil", blockedUntil)
            );
        }
    }

}
