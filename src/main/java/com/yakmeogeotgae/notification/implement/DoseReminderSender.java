package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyMemberReader;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.dto.result.DoseToRemind;
import com.yakmeogeotgae.notification.domain.Notification;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseReminderSender {

    private final FamilyReader familyReader;
    private final FamilyMemberReader familyMemberReader;
    private final NotificationSender notificationSender;

    /**
     * 한 가족의 예정 시각이 같은 복용을 받는다. 가족마다 다른 작업으로 보내 한 가족의 실패가 다른 가족에 번지지 않는다. 한꺼번에 많이 보내, 완료 알림과 잔소리의 실행기를 함께 쓰지 않는다.
     */
    @Async("doseReminderExecutor")
    public void send(Long familyId, List<DoseToRemind> doses) {
        Family family = familyReader.find(familyId);
        List<Long> receiverIds = familyMemberReader.findMemberIds(family.getId());
        Notification notification = createNotification(family, doses);

        notificationSender.send(receiverIds, notification);
    }

    private Notification createNotification(Family family, List<DoseToRemind> doses) {
        String familyName = family.getName().value();
        DoseToRemind first = doses.getFirst();

        if (first.progressStatus() == DoseProgressStatus.MISSED) {
            return Notification.dosesMissed(family.getId(), familyName, first.scheduledAt(), doses.size());
        }

        if (doses.size() > 1) {
            return Notification.dosesDue(family.getId(), familyName, first.scheduledAt(), doses.size());
        }

        return Notification.doseDue(
            family.getId(),
            familyName,
            first.scheduledAt(),
            first.doseId(),
            first.petName(),
            first.medicineName(),
            first.amount(),
            first.unit()
        );
    }

}
