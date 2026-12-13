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

/** 틀린 입력 하나(R-FAMILY-11). 초대 코드 입력 제한은 연관관계 없이 ID로 가리킨다. */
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

    public static FailedAttempt of(Long inviteAttemptLimitId, LocalDateTime failedAt) {
        FailedAttempt failedAttempt = new FailedAttempt();

        failedAttempt.inviteAttemptLimitId = requireNonNull(inviteAttemptLimitId, "inviteAttemptLimitId");
        failedAttempt.failedAt = requireNonNull(failedAt, "failedAt");

        return failedAttempt;
    }

    /** 틀리게 입력하고 세는 시간이 지났으면 세지 않는다. 세는 시간이 된 순간부터 지난 것이다. */
    public boolean isOutOfCountingPeriod(LocalDateTime now) {
        return !now.isBefore(failedAt.plus(COUNTING_PERIOD));
    }

}
