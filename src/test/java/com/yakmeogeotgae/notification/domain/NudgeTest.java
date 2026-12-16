package com.yakmeogeotgae.notification.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NudgeTest {

    private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 12, 17, 8, 0);

    @Covers({"196:AC-7", "R-NOTI-4"})
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-17T08:00:00", "2026-12-17T08:00:01", "2026-12-17T23:59:59"})
    void 예정_시각부터_예정한_날이_끝나기_전까지_보내면_보낸_시각이_남는다(LocalDateTime now) {
        var nudge = sendAt(now);

        assertThat(nudge.getSentAt()).isEqualTo(now);
    }

    @Covers({"196:AC-6", "R-NOTI-4"})
    @Test
    void 예정_시각_전에_보내면_아직_보낼_수_없다고_거절한다() {
        assertRejected(() -> sendAt(SCHEDULED_AT.minusSeconds(1)), ErrorCode.NUDGE_NOT_OPEN);
    }

    @Covers({"196:AC-8", "R-NOTI-4"})
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-18T00:00:00", "2026-12-18T00:00:01"})
    void 예정한_날의_다음_날_0시부터_보내면_보낼_수_있는_시간이_지났다고_거절한다(LocalDateTime now) {
        assertRejected(() -> sendAt(now), ErrorCode.NUDGE_CLOSED);
    }

    @Covers({"196:AC-13", "R-NOTI-4"})
    @Test
    void 받는_사람에_보내는_사람이_있으면_거절한다() {
        assertRejectedField(
            () -> Nudge.send(3L, 41L, SCHEDULED_AT, 5L, List.of(6L, 5L), NudgePhrase.TIME_TO_GIVE, SCHEDULED_AT),
            "receiverIds"
        );
    }

    private static Nudge sendAt(LocalDateTime now) {
        return Nudge.send(3L, 41L, SCHEDULED_AT, 5L, List.of(6L), NudgePhrase.TIME_TO_GIVE, now);
    }

}
