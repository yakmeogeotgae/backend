package com.yakmeogeotgae.notification.implement;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 확인한 분은 메모리에만 둔다. 서버가 꺼져 있던 동안의 알림은 보내지 않기로 해, 저장하지 않는다. */
@Component
@RequiredArgsConstructor
public class DoseReminderTracker {

    private static final int CATCH_UP_MINUTES = 5;

    private final DoseReminderNotifier doseReminderNotifier;

    private LocalDateTime nextMinute;

    /** 아직 확인하지 않은 분부터 지금 분까지 확인한다. 실패하면 그 분에서 멈추고, 다음에 부를 때 그 분부터 다시 확인한다. */
    public int notifyUnchecked(LocalDateTime now) {
        LocalDateTime thisMinute = now.truncatedTo(ChronoUnit.MINUTES);
        nextMinute = findFirstMinute(thisMinute);

        int count = 0;
        while (!nextMinute.isAfter(thisMinute)) {
            count += doseReminderNotifier.notifyReminders(nextMinute);
            nextMinute = nextMinute.plusMinutes(1);
        }

        return count;
    }

    private LocalDateTime findFirstMinute(LocalDateTime thisMinute) {
        if (nextMinute == null) {
            return thisMinute;
        }
        LocalDateTime earliest = thisMinute.minusMinutes(CATCH_UP_MINUTES);

        return nextMinute.isBefore(earliest) ? earliest : nextMinute;
    }

}
