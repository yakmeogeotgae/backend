package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.FailedAttempt;
import com.yakmeogeotgae.family.domain.InviteAttemptLimit;
import com.yakmeogeotgae.family.infrastructure.FailedAttemptRepository;
import com.yakmeogeotgae.family.infrastructure.InviteAttemptLimitRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class InviteAttemptLimitManager {

    private final InviteAttemptLimitRepository inviteAttemptLimitRepository;
    private final FailedAttemptRepository failedAttemptRepository;

    @Transactional
    public InviteAttemptLimit recordFailedAttempt(Long memberId, LocalDateTime now) {
        InviteAttemptLimit limit = inviteAttemptLimitRepository
            .findByMemberIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseGet(() -> inviteAttemptLimitRepository.save(InviteAttemptLimit.create(memberId)));

        List<FailedAttempt> previousAttempts = failedAttemptRepository
            .findAllByInviteAttemptLimitIdAndStatus(limit.getId(), EntityStatus.ACTIVE);

        limit.recordFailedAttempt(previousAttempts, now);
        failedAttemptRepository.save(FailedAttempt.record(limit.getId(), now));

        return limit;
    }

}
