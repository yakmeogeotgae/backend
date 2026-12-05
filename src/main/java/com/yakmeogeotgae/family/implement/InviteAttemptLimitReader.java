package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteAttemptLimit;
import com.yakmeogeotgae.family.infrastructure.InviteAttemptLimitRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InviteAttemptLimitReader {

    private final InviteAttemptLimitRepository inviteAttemptLimitRepository;

    /** 회원의 초대 코드 입력 제한을 찾는다. 틀리게 입력한 적이 없으면 없다. */
    public Optional<InviteAttemptLimit> find(Long memberId) {
        return inviteAttemptLimitRepository.findByMemberIdAndStatus(memberId, EntityStatus.ACTIVE);
    }

}
