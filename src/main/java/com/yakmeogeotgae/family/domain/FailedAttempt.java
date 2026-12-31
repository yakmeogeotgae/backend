package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "invite_attempt_failure")
public class FailedAttempt extends BaseEntity {

    private static final Duration COUNTING_PERIOD = Duration.ofMinutes(10);

    @Column(nullable = false)
    private Long inviteAttemptLimitId;

    @Column(nullable = false)
    private LocalDateTime failedAt;

    public static FailedAttempt record(Long inviteAttemptLimitId, LocalDateTime failedAt) {
        FailedAttempt failedAttempt = new FailedAttempt();

        failedAttempt.inviteAttemptLimitId = requireNonNull(inviteAttemptLimitId, "inviteAttemptLimitId");
        failedAttempt.failedAt = requireNonNull(failedAt, "failedAt");

        return failedAttempt;
    }

    public boolean isOutOfCountingPeriod(LocalDateTime now) {
        return !now.isBefore(failedAt.plus(COUNTING_PERIOD));
    }

}
