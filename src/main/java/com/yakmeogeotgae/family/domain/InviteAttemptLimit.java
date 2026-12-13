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

/** 초대 코드를 여러 번 틀린 회원의 입력을 잠시 막는 것(R-FAMILY-11). 회원마다 하나이고, 회원은 연관관계 없이 ID로 가리킨다. */
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class InviteAttemptLimit extends BaseEntity {

    private static final int FAILED_ATTEMPT_LIMIT = 5;
    private static final Duration BLOCK_PERIOD = Duration.ofMinutes(10);

    @Column(nullable = false, unique = true)
    private Long memberId;

    /** 제한에 걸린 적이 없으면 null이다. */
    private LocalDateTime blockedUntil;

    public static InviteAttemptLimit of(Long memberId) {
        InviteAttemptLimit limit = new InviteAttemptLimit();

        limit.memberId = requireNonNull(memberId, "memberId");

        return limit;
    }

    /**
     * 이번 틀린 입력을 반영한다. 이전의 틀린 입력 가운데 세는 시간이 지난 것은 삭제하고, 남은 것과 이번 것을 합쳐 정한 횟수가 되면 풀리는 시각을 정한다.
     * 이번 틀린 입력의 저장은 부르는 쪽이 한다.
     */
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
