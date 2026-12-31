package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.medication.dto.result.DoseToRemind;
import com.yakmeogeotgae.medication.implement.DoseReader;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseReminderNotifier {

    private final DoseReader doseReader;
    private final DoseReminderSender doseReminderSender;

    /** 보내기로 한 알림의 수를 돌려준다. 다른 스레드에서 보내므로 실제로 보낸 수와 다를 수 있다. */
    public int notifyReminders(LocalDateTime now) {
        Map<ReminderKey, List<DoseToRemind>> reminders = doseReader.findToRemind(now)
            .stream()
            .collect(Collectors.groupingBy(ReminderKey::from, LinkedHashMap::new, Collectors.toList()));

        reminders.forEach((key, doses) -> doseReminderSender.send(key.familyId(), doses));

        return reminders.size();
    }

    private record ReminderKey(
        Long familyId,
        LocalDateTime scheduledAt
    ) {

        private static ReminderKey from(DoseToRemind dose) {
            return new ReminderKey(dose.familyId(), dose.scheduledAt());
        }

    }

}
