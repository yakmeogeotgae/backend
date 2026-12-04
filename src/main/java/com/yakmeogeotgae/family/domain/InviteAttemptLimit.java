package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 초대 코드를 여러 번 틀린 회원의 입력을 잠시 막는 것(R-FAMILY-11). 회원마다 하나이고, 회원은 연관관계 없이 ID로 가리킨다. */
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class InviteAttemptLimit extends BaseEntity {

    private static final Duration COUNTING_PERIOD = Duration.ofMinutes(10);
    private static final int FAILED_ATTEMPT_LIMIT = 5;
    private static final Duration BLOCK_PERIOD = Duration.ofMinutes(10);

    @Column(nullable = false, unique = true)
    private Long memberId;

    /** 제한에 걸린 적이 없으면 null이다. */
    private LocalDateTime blockedUntil;

    /** 최근에 틀리게 입력한 시각들. */
    @ElementCollection
    @CollectionTable(name = "invite_attempt_failure", joinColumns = @JoinColumn(name = "invite_attempt_limit_id"))
    @Column(name = "failed_at", nullable = false)
    private List<LocalDateTime> failedAttemptTimes = new ArrayList<>();

    public static InviteAttemptLimit of(Long memberId) {
        InviteAttemptLimit limit = new InviteAttemptLimit();

        limit.memberId = requireNonNull(memberId, "memberId");

        return limit;
    }

    /** 틀린 입력을 기록한다. 세는 시간이 지난 틀린 입력은 지우고, 남은 틀린 입력이 정한 횟수가 되면 풀리는 시각을 정한다. */
    public void recordFailedAttempt(LocalDateTime now) {
        requireNonNull(now, "now");

        failedAttemptTimes.removeIf(failedAt -> !now.isBefore(failedAt.plus(COUNTING_PERIOD)));
        failedAttemptTimes.add(now);

        if (failedAttemptTimes.size() >= FAILED_ATTEMPT_LIMIT) {
            blockedUntil = now.plus(BLOCK_PERIOD);
        }
    }

    /** 제한에 걸려 있으면 풀리는 시각을 담아 거절한다. */
    public void validateAllowed(LocalDateTime now) {
        if (blockedUntil != null && now.isBefore(blockedUntil)) {
            throw CustomException.withData(
                ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED,
                Map.of("blockedUntil", blockedUntil)
            );
        }
    }

}
