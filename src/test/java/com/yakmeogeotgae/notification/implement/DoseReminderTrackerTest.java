package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;

class DoseReminderTrackerTest {

    private static final LocalDateTime EIGHT = LocalDateTime.of(2026, 12, 17, 8, 0);

    private final DoseReminderNotifier doseReminderNotifier = mock(DoseReminderNotifier.class);
    private final DoseReminderTracker doseReminderTracker = new DoseReminderTracker(doseReminderNotifier);

    @Test
    void 서버가_켜진_뒤_처음_확인하면_그_분만_확인한다() {
        doseReminderTracker.notifyUnchecked(EIGHT.plusSeconds(20));

        verify(doseReminderNotifier).notifyReminders(EIGHT);
        verifyNoMoreInteractions(doseReminderNotifier);
    }

    @Test
    void 확인이_실패한_분은_다음_확인에서_그_분의_것과_함께_확인하고_알림의_수를_더해_돌려준다() {
        when(doseReminderNotifier.notifyReminders(EIGHT)).thenThrow(new QueryTimeoutException("쿼리"))
            .thenReturn(2);
        when(doseReminderNotifier.notifyReminders(EIGHT.plusMinutes(1))).thenReturn(1);
        assertThatThrownBy(() -> doseReminderTracker.notifyUnchecked(EIGHT.plusSeconds(20)))
            .isInstanceOf(QueryTimeoutException.class);

        int count = doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(1).plusSeconds(20));

        assertThat(count).isEqualTo(3);
    }

    @Test
    void 따라잡은_뒤의_분이_실패해도_따라잡은_분은_다시_확인하지_않는다() {
        when(doseReminderNotifier.notifyReminders(EIGHT)).thenThrow(new QueryTimeoutException("쿼리"))
            .thenReturn(1);
        when(doseReminderNotifier.notifyReminders(EIGHT.plusMinutes(1))).thenThrow(new QueryTimeoutException("쿼리"))
            .thenReturn(1);
        assertThatThrownBy(() -> doseReminderTracker.notifyUnchecked(EIGHT)).isInstanceOf(QueryTimeoutException.class);
        assertThatThrownBy(() -> doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(1)))
            .isInstanceOf(QueryTimeoutException.class);

        doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(2));

        verify(doseReminderNotifier, times(2)).notifyReminders(EIGHT);
    }

    @Test
    void 확인하지_못하고_지나간_분은_다음_확인에서_이른_것부터_한_번씩만_확인한다() {
        doseReminderTracker.notifyUnchecked(EIGHT.plusSeconds(20));

        doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(3).plusSeconds(20));
        doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(4).plusSeconds(20));

        var inOrder = inOrder(doseReminderNotifier);
        inOrder.verify(doseReminderNotifier).notifyReminders(EIGHT);
        inOrder.verify(doseReminderNotifier).notifyReminders(EIGHT.plusMinutes(1));
        inOrder.verify(doseReminderNotifier).notifyReminders(EIGHT.plusMinutes(2));
        inOrder.verify(doseReminderNotifier).notifyReminders(EIGHT.plusMinutes(3));
        inOrder.verify(doseReminderNotifier).notifyReminders(EIGHT.plusMinutes(4));
        verifyNoMoreInteractions(doseReminderNotifier);
    }

    @ParameterizedTest
    @CsvSource({"5, 0", "6, 1"})
    void 확인이_계속_실패하다_성공하면_5분_전의_것까지_확인하고_그보다_이른_것은_확인하지_않는다(
        int minutesUntilSuccess,
        int minutesToFirst
    ) {
        doseReminderTracker.notifyUnchecked(EIGHT.minusMinutes(1));
        when(doseReminderNotifier.notifyReminders(any())).thenThrow(new QueryTimeoutException("쿼리"));
        for (int i = 0; i < minutesUntilSuccess; i++) {
            var failedAt = EIGHT.plusMinutes(i);
            assertThatThrownBy(() -> doseReminderTracker.notifyUnchecked(failedAt))
                .isInstanceOf(QueryTimeoutException.class);
        }
        reset(doseReminderNotifier);

        doseReminderTracker.notifyUnchecked(EIGHT.plusMinutes(minutesUntilSuccess));

        var checked = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(doseReminderNotifier, atLeastOnce()).notifyReminders(checked.capture());
        assertThat(checked.getAllValues())
            .startsWith(EIGHT.plusMinutes(minutesToFirst))
            .endsWith(EIGHT.plusMinutes(minutesUntilSuccess))
            .hasSize(6);
    }

}
