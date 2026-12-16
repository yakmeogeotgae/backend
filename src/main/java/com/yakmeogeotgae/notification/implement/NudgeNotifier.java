package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NudgeNotifier {

    private final FamilyReader familyReader;
    private final MemberReader memberReader;
    private final NotificationSender notificationSender;

    /** 잔소리가 커밋된 뒤에 부른다. 다른 스레드에서 보내, 보내지 못하거나 늦어도 잔소리의 요청은 그대로 끝난다. */
    @Async("notificationExecutor")
    public void notifyNudge(DoseToNudge dose, Long senderId, NewNudge newNudge) {
        Family family = familyReader.find(dose.familyId());
        Member sender = memberReader.find(senderId);
        Notification notification = Notification.nudge(
            family.getId(),
            family.getName().value(),
            sender.getNickname().value(),
            newNudge.phrase(),
            dose.petName(),
            dose.scheduledAt(),
            dose.doseId()
        );

        notificationSender.send(newNudge.receiverIds(), notification);
    }

}
