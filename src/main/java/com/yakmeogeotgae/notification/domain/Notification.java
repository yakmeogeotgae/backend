package com.yakmeogeotgae.notification.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * 회원의 기기에 보내는 푸시. {@code scheduledAt}은 미복용 알림과 잔소리에만 있고, {@code doseId}는 먹일 복용 하나를 알릴 때와 잔소리에만 있다.
 */
public record Notification(
    String title,
    String body,
    NotificationType type,
    Long familyId,
    @Nullable
    LocalDateTime scheduledAt,
    @Nullable
    Long doseId
) {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN);

    public static Notification doseGiven(
        Long familyId,
        String familyName,
        String recorderNickname,
        String petName,
        String medicineName
    ) {
        String body = "%s님께서 %s의 약을 먹였어요 (%s)".formatted(recorderNickname, petName, medicineName);

        return new Notification(familyName, body, NotificationType.DOSE_GIVEN, familyId, null, null);
    }

    public static Notification doseDue(
        Long familyId,
        String familyName,
        LocalDateTime scheduledAt,
        Long doseId,
        String petName,
        String medicineName,
        BigDecimal amount,
        String unit
    ) {
        String body = "%s %s %s %s%s 먹일 시간이에요".formatted(
            scheduledAt.format(TIME_FORMAT),
            petName,
            medicineName,
            amount.stripTrailingZeros().toPlainString(),
            unit
        );

        return new Notification(familyName, body, NotificationType.DOSE_DUE, familyId, scheduledAt, doseId);
    }

    public static Notification dosesDue(Long familyId, String familyName, LocalDateTime scheduledAt, int count) {
        String body = "%s에 먹일 약이 %d개 있어요".formatted(scheduledAt.format(TIME_FORMAT), count);

        return new Notification(familyName, body, NotificationType.DOSE_DUE, familyId, scheduledAt, null);
    }

    public static Notification dosesMissed(Long familyId, String familyName, LocalDateTime scheduledAt, int count) {
        String body = "%s 약 %d개를 놓쳤어요. 먹였다면 기록해 주세요".formatted(scheduledAt.format(TIME_FORMAT), count);

        return new Notification(familyName, body, NotificationType.DOSE_MISSED, familyId, scheduledAt, null);
    }

    public static Notification nudge(
        Long familyId,
        String familyName,
        String senderNickname,
        NudgePhrase phrase,
        String petName,
        LocalDateTime scheduledAt,
        Long doseId
    ) {
        String title = "%s · %s".formatted(familyName, senderNickname);
        String body = phrase.textFor(petName);

        return new Notification(title, body, NotificationType.NUDGE, familyId, scheduledAt, doseId);
    }

}
