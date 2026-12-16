package com.yakmeogeotgae.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;

class NotificationTest {

    @Covers("194:AC-1")
    @Test
    void 완료_알림의_제목은_가족_이름이고_본문에는_먹인_회원과_반려동물과_약의_이름이_있다() {
        var notification = Notification.doseGiven(3L, "우리 가족", "누나", "콩이", "넥스가드");

        assertThat(notification.title()).isEqualTo("우리 가족");
        assertThat(notification.body()).isEqualTo("누나님께서 콩이의 약을 먹였어요 (넥스가드)");
        assertThat(notification.type()).isEqualTo(NotificationType.DOSE_GIVEN);
        assertThat(notification.familyId()).isEqualTo(3L);
    }

}
