package com.yakmeogeotgae.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NotificationTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 17);

    @Covers("194:AC-1")
    @Test
    void 완료_알림의_제목은_가족_이름이고_본문에는_먹인_회원과_반려동물과_약의_이름이_있다() {
        var notification = Notification.doseGiven(3L, "우리 가족", "누나", "콩이", "넥스가드");

        assertThat(notification.title()).isEqualTo("우리 가족");
        assertThat(notification.body()).isEqualTo("누나님께서 콩이의 약을 먹였어요 (넥스가드)");
        assertThat(notification.type()).isEqualTo(NotificationType.DOSE_GIVEN);
        assertThat(notification.familyId()).isEqualTo(3L);
    }

    @Covers("195:AC-1")
    @ParameterizedTest
    @CsvSource(textBlock = """
        08:00, 1.0,  정,   오전 8:00 콩이 넥스가드 1정 먹일 시간이에요
        20:05, 0.5,  정,   오후 8:05 콩이 넥스가드 0.5정 먹일 시간이에요
        00:00, 10.0, ml,   오전 12:00 콩이 넥스가드 10ml 먹일 시간이에요
        12:00, 1.5,  스푼, 오후 12:00 콩이 넥스가드 1.5스푼 먹일 시간이에요
        """)
    void 먹일_복용이_하나인_알림의_본문에는_시각과_반려동물과_약의_이름과_소수가_0이면_정수인_양이_있다(
        LocalTime time,
        BigDecimal amount,
        String unit,
        String expected
    ) {
        var scheduledAt = DATE.atTime(time);

        var notification = Notification.doseDue(3L, "우리 가족", scheduledAt, 41L, "콩이", "넥스가드", amount, unit);

        assertThat(notification)
            .isEqualTo(new Notification("우리 가족", expected, NotificationType.DOSE_DUE, 3L, scheduledAt, 41L));
    }

    @Covers("195:AC-2")
    @Test
    void 먹일_복용이_여럿인_알림의_본문에는_시각과_개수가_있고_복용_id는_없다() {
        var scheduledAt = DATE.atTime(8, 0);

        var notification = Notification.dosesDue(3L, "우리 가족", scheduledAt, 3);

        assertThat(notification).isEqualTo(
            new Notification("우리 가족", "오전 8:00에 먹일 약이 3개 있어요", NotificationType.DOSE_DUE, 3L, scheduledAt, null)
        );
    }

    @Covers("195:AC-5")
    @Test
    void 놓침의_알림의_본문에는_시각과_개수가_있고_복용_id는_없다() {
        var scheduledAt = DATE.atTime(8, 0);

        var notification = Notification.dosesMissed(3L, "우리 가족", scheduledAt, 3);

        assertThat(notification).isEqualTo(
            new Notification(
                "우리 가족",
                "오전 8:00 약 3개를 놓쳤어요. 먹였다면 기록해 주세요",
                NotificationType.DOSE_MISSED,
                3L,
                scheduledAt,
                null
            )
        );
    }

    @Covers({"196:AC-1", "196:AC-3"})
    @Test
    void 잔소리의_제목은_가족_이름과_보낸_회원의_닉네임이고_본문은_고른_문구이고_예정_시각과_복용_id가_있다() {
        var scheduledAt = DATE.atTime(8, 0);

        var notification = Notification.nudge(3L, "우리 가족", "누나", NudgePhrase.TAKE_CARE, "콩이", scheduledAt, 41L);

        assertThat(notification).isEqualTo(
            new Notification("우리 가족 · 누나", "콩이 약 챙겨 주세요", NotificationType.NUDGE, 3L, scheduledAt, 41L)
        );
    }

}
