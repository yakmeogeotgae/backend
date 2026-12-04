package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteAttemptLimit;
import com.yakmeogeotgae.family.infrastructure.InviteAttemptLimitRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class InviteAttemptLimitManager {

    private final InviteAttemptLimitRepository inviteAttemptLimitRepository;

    /** 회원의 초대 코드 입력 제한에 틀린 입력을 기록해 돌려준다. 입력 제한이 없으면 만든다. */
    @Transactional
    public InviteAttemptLimit recordFailedAttempt(Long memberId, LocalDateTime now) {
        InviteAttemptLimit limit = inviteAttemptLimitRepository
            .findByMemberIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseGet(() -> inviteAttemptLimitRepository.save(InviteAttemptLimit.of(memberId)));

        limit.recordFailedAttempt(now);

        return limit;
    }

}
