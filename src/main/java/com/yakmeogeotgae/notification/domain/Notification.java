package com.yakmeogeotgae.notification.domain;

/** 회원의 기기에 보내는 푸시. */
public record Notification(
    String title,
    String body,
    NotificationType type,
    Long familyId
) {

    public static Notification doseGiven(
        Long familyId,
        String familyName,
        String recorderNickname,
        String petName,
        String medicineName
    ) {
        String body = "%s님께서 %s의 약을 먹였어요 (%s)".formatted(recorderNickname, petName, medicineName);

        return new Notification(familyName, body, NotificationType.DOSE_GIVEN, familyId);
    }

}
