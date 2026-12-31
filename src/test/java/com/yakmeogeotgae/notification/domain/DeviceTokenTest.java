package com.yakmeogeotgae.notification.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

class DeviceTokenTest {

    @Test
    void 기기_토큰이_501자이면_등록을_거절하고_500자이면_받는다() {
        assertRejectedField(() -> DeviceToken.register(1L, "가".repeat(501)), "deviceToken");

        assertThatCode(() -> DeviceToken.register(1L, "가".repeat(500))).doesNotThrowAnyException();
    }

}
