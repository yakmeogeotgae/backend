package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.domain.DoseGiven;
import com.yakmeogeotgae.medication.dto.result.GivenDose;
import com.yakmeogeotgae.medication.implement.DoseReader;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import com.yakmeogeotgae.notification.domain.Notification;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class DoseGivenNotifier {

    private final DoseReader doseReader;
    private final FamilyReader familyReader;
    private final MemberReader memberReader;
    private final NotificationSender notificationSender;

    /** 기록이 커밋된 뒤 다른 스레드에서 보내, 보내지 못하거나 늦어도 기록의 요청은 그대로 끝난다. 실패를 받을 곳이 없어 로그만 남긴다. */
    @Async
    @TransactionalEventListener
    public void notifyDoseGiven(DoseGiven doseGiven) {
        try {
            send(doseGiven);
        } catch (RuntimeException e) {
            log.warn(
                "[DoseGivenNotifier] 완료 알림 실패 - doseId={}, recorderId={}",
                doseGiven.doseId(),
                doseGiven.recorderId(),
                e
            );
        }
    }

    private void send(DoseGiven doseGiven) {
        GivenDose dose = doseReader.findGiven(doseGiven.doseId());
        Family family = familyReader.find(dose.familyId());
        Member recorder = memberReader.find(doseGiven.recorderId());
        List<Long> receiverIds = familyReader.findMembers(family.getId())
            .stream()
            .map(Member::getId)
            .filter(memberId -> !memberId.equals(recorder.getId()))
            .toList();
        Notification notification = Notification.doseGiven(
            family.getId(),
            family.getName().value(),
            recorder.getNickname().value(),
            dose.petName(),
            dose.medicineName()
        );

        notificationSender.send(receiverIds, notification);
    }

}
