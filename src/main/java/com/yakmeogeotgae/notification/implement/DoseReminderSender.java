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
     * 한 가족의 예정 시각이 같은 복용을 받는다. 가족마다 다른 작업으로 보내 한 가족의 실패가 다른 가족에 번지지 않는다. 알림 전용 실행기는 가득 차면 작업을 버려, 한꺼번에 많이 보내는 여기서는 쓰지
     * 않는다.
     */
    @Async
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
