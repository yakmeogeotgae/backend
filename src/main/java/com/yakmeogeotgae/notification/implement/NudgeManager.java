package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyDeleted;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.notification.domain.NudgeReceiver;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class NudgeManager {

    private final NudgeRepository nudgeRepository;
    private final NudgeReceiverRepository nudgeReceiverRepository;
    private final NudgeValidator nudgeValidator;
    private final FamilyReader familyReader;

    /** 처음 받는 구성원에게는 잠글 잔소리가 없어, 가족의 차례를 기다린 뒤에 대기 중인지 확인한다. 복용의 거절이 받는 사람의 거절보다 먼저다. */
    @Transactional
    public Nudge send(DoseToNudge dose, Long senderId, NewNudge newNudge, LocalDateTime now) {
        nudgeValidator.validateDose(dose);
        Nudge nudge = Nudge.send(
            dose.familyId(),
            dose.doseId(),
            dose.scheduledAt(),
            senderId,
            newNudge.receiverIds(),
            newNudge.phrase(),
            now
        );

        Family family = familyReader.findToChange(dose.familyId());
        nudgeValidator.validateReceivers(family.getId(), newNudge.receiverIds(), now);

        Nudge saved = nudgeRepository.save(nudge);
        List<NudgeReceiver> receivers = newNudge.receiverIds()
            .stream()
            .map(receiverId -> NudgeReceiver.create(saved.getId(), receiverId))
            .toList();
        nudgeReceiverRepository.saveAll(receivers);

        return saved;
    }

    /** 잔소리가 복용을 외래 키로 가리켜, 복용보다 먼저 지운다. */
    @EventListener
    @Order(1)
    @Transactional
    public void eraseAllOfFamily(FamilyDeleted familyDeleted) {
        nudgeReceiverRepository.deleteAllByFamilyId(familyDeleted.familyId());
        nudgeRepository.deleteAllByFamilyId(familyDeleted.familyId());
    }

}
