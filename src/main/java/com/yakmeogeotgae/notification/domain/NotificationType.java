package com.yakmeogeotgae.notification.domain;

/** 앱이 푸시의 {@code type}으로 받아 알림을 구분한다. */
public enum NotificationType {
    DOSE_GIVEN,
    DOSE_DUE,
    DOSE_MISSED,
    NUDGE
}
