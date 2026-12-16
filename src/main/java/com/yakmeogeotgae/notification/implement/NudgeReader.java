package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NudgeReader {

    private final NudgeRepository nudgeRepository;

    /** 다른 가족에서 받은 잔소리는 보지 않는다. */
    public List<WaitingReceiver> findWaitingReceivers(Long familyId, List<Long> memberIds, LocalDateTime now) {
        LocalDateTime waitingStart = Nudge.waitingStartAt(now);
        List<WaitingReceiver> waitingReceivers = nudgeRepository
            .findSentAfter(familyId, memberIds, waitingStart, EntityStatus.ACTIVE)
            .stream()
            .map(found -> WaitingReceiver.of(found.getReceiver(), found.getNudge()))
            .toList();

        return waitingReceivers;
    }

}
