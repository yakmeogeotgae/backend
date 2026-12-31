package com.yakmeogeotgae.notification.fixture;

import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.domain.NudgeReceiver;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import java.time.LocalDateTime;
import java.util.List;

public final class NudgeFixture {

    private NudgeFixture() {
    }

    /** 예정 시각에 보낸다. 가족, 복용, 회원은 저장한 것이어야 한다. CI의 PostgreSQL에는 외래 키가 있다. */
    public static void saveNudge(
        NudgeRepository nudgeRepository,
        NudgeReceiverRepository nudgeReceiverRepository,
        Long familyId,
        Long doseId,
        Long senderId,
        Long receiverId,
        LocalDateTime sentAt
    ) {
        var nudge = nudgeRepository.saveAndFlush(
            Nudge.send(familyId, doseId, sentAt, senderId, List.of(receiverId), NudgePhrase.TIME_TO_GIVE, sentAt)
        );

        nudgeReceiverRepository.saveAndFlush(NudgeReceiver.create(nudge.getId(), receiverId));
    }

}
