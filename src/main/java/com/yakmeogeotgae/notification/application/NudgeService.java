package com.yakmeogeotgae.notification.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.medication.implement.DoseReader;
import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.notification.implement.NudgeManager;
import com.yakmeogeotgae.notification.implement.NudgeNotifier;
import com.yakmeogeotgae.notification.implement.NudgeReader;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NudgeService {

    private final FamilyReader familyReader;
    private final DoseReader doseReader;
    private final NudgeReader nudgeReader;
    private final NudgeManager nudgeManager;
    private final NudgeNotifier nudgeNotifier;

    /** 트랜잭션을 열지 않는다. 잔소리의 저장이 커밋된 뒤에 푸시를 맡겨야, 저장되지 않은 잔소리의 푸시가 가지 않는다. */
    public void sendNudge(Long memberId, Long familyId, Long doseId, NewNudge newNudge) {
        LocalDateTime now = LocalDateTime.now();

        Family family = familyReader.findAsMember(familyId, memberId);
        DoseToNudge dose = doseReader.findToNudge(family.getId(), doseId);
        Nudge nudge = nudgeManager.send(dose, memberId, newNudge, now);
        nudgeNotifier.notifyNudge(dose, memberId, newNudge);

        log.info("[NudgeService] 잔소리 보내기 - nudgeId={}, doseId={}, memberId={}", nudge.getId(), doseId, memberId);
    }

    public List<ReceiverToNudge> findReceivers(Long memberId, Long familyId) {
        LocalDateTime now = LocalDateTime.now();

        Family family = familyReader.findAsMember(familyId, memberId);
        List<ReceiverToNudge> receivers = nudgeReader.findReceivers(family.getId(), memberId, now);

        return receivers;
    }

}
