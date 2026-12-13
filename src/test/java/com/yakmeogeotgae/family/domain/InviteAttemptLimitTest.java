package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InviteAttemptLimitTest {

    private static final Long MEMBER_ID = 7L;
    private static final LocalDateTime FIRST = LocalDateTime.of(2026, 12, 5, 10, 0, 0);
    private static final Long LIMIT_ID = 1L;

    /** 저장한 틀린 입력을 대신한다. */
    private final List<FailedAttempt> attempts = new ArrayList<>();

    @Covers({"63:AC-1", "63:AC-2", "R-FAMILY-11"})
    @Test
    void 네_번_틀릴_때까지는_걸리지_않고_다섯_번째_틀린_입력의_10분_뒤까지_걸린다() {
        var limit = failedFourTimes();

        assertAllowed(limit, FIRST.plusMinutes(4));

        fail(limit, FIRST.plusMinutes(4));

        assertBlocked(() -> limit.validateAllowed(FIRST.plusMinutes(4)), FIRST.plusMinutes(14));
    }

    @Covers({"63:AC-3", "R-FAMILY-11"})
    @ParameterizedTest
    @CsvSource({"2026-12-05T10:09:59, true", "2026-12-05T10:10:00, false", "2026-12-05T10:10:01, false"})
    void 틀린_입력은_10분이_된_순간부터_세지_않는다(LocalDateTime fifth, boolean blocked) {
        var limit = failedFourTimes();

        fail(limit, fifth);

        if (blocked) {
            assertBlocked(() -> limit.validateAllowed(fifth), fifth.plusMinutes(10));
        } else {
            assertAllowed(limit, fifth);
        }
    }

    @Covers("63:AC-4")
    @Test
    void 틀리게_입력한_시각에서_거꾸로_10분_안의_틀린_입력을_센다() {
        var limit = InviteAttemptLimit.of(MEMBER_ID);
        fail(limit, FIRST);
        fail(limit, FIRST.plusMinutes(9));
        fail(limit, FIRST.plusMinutes(9));
        fail(limit, FIRST.plusMinutes(9));

        fail(limit, FIRST.plusMinutes(11));

        assertAllowed(limit, FIRST.plusMinutes(11));

        fail(limit, FIRST.plusMinutes(12));

        assertBlocked(() -> limit.validateAllowed(FIRST.plusMinutes(12)), FIRST.plusMinutes(22));
    }

    @Covers({"63:AC-6", "R-FAMILY-11"})
    @ParameterizedTest
    @CsvSource({"2026-12-05T10:13:59, true", "2026-12-05T10:14:00, false", "2026-12-05T10:14:01, false"})
    void 걸린_회원은_풀리는_시각이_된_순간부터_입력한다(LocalDateTime now, boolean blocked) {
        var limit = failedFourTimes();
        fail(limit, FIRST.plusMinutes(4));

        if (blocked) {
            assertBlocked(() -> limit.validateAllowed(now), FIRST.plusMinutes(14));
        } else {
            assertAllowed(limit, now);
        }
    }

    @Covers("63:AC-7")
    @Test
    void 제한이_풀린_뒤에는_제한_전의_틀린_입력을_세지_않고_새로_다섯_번_틀리면_걸린다() {
        var limit = failedFourTimes();
        fail(limit, FIRST.plusMinutes(4));
        var released = FIRST.plusMinutes(14);

        for (int i = 0; i < 4; i++) {
            fail(limit, released);
        }

        assertAllowed(limit, released);

        fail(limit, released);

        assertBlocked(() -> limit.validateAllowed(released), released.plusMinutes(10));
    }

    /** {@link #FIRST}부터 1분 간격으로 네 번 틀린 입력 제한. */
    private InviteAttemptLimit failedFourTimes() {
        var limit = InviteAttemptLimit.of(MEMBER_ID);

        for (int minute = 0; minute < 4; minute++) {
            fail(limit, FIRST.plusMinutes(minute));
        }

        return limit;
    }

    /** 구현 계층처럼 삭제되지 않은 틀린 입력을 넘기고 이번 틀린 입력을 더한다. */
    private void fail(InviteAttemptLimit limit, LocalDateTime now) {
        attempts.removeIf(FailedAttempt::isDeleted);
        limit.recordFailedAttempt(attempts, now);
        attempts.add(FailedAttempt.of(LIMIT_ID, now));
    }

    private void assertAllowed(InviteAttemptLimit limit, LocalDateTime now) {
        assertThatCode(() -> limit.validateAllowed(now)).doesNotThrowAnyException();
    }

    private void assertBlocked(ThrowingCallable call, LocalDateTime blockedUntil) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode())
                    .isEqualTo(ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED);
                assertThat(e.getData())
                    .isEqualTo(Map.of("blockedUntil", blockedUntil));
            });
    }

}
