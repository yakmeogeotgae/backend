package com.yakmeogeotgae.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class RefreshTokenTest {

    private static final String FIRST = "a".repeat(64);
    private static final String SECOND = "b".repeat(64);
    private static final String THIRD = "c".repeat(64);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 9, 0);

    @Covers("R-AUTH-4")
    @Test
    void 재발급하면_해시가_새_것으로_바뀌고_앞의_것은_직전의_것으로_남는다() {
        RefreshToken refreshToken = RefreshToken.issue(7L, FIRST);

        refreshToken.reissue(SECOND);

        assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(SECOND);
        assertThat(refreshToken.getPreviousRefreshTokenHash()).isEqualTo(FIRST);
    }

    @Covers("R-AUTH-4")
    @Test
    void 두_번_재발급하면_직전의_것_하나만_남는다() {
        RefreshToken refreshToken = RefreshToken.issue(7L, FIRST);

        refreshToken.reissue(SECOND);
        refreshToken.reissue(THIRD);

        assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(THIRD);
        assertThat(refreshToken.getPreviousRefreshTokenHash()).isEqualTo(SECOND);
    }

    @Covers("R-AUTH-5")
    @Test
    void 로그아웃한_로그인은_재발급하지_못하고_해시가_바뀌지_않는다() {
        RefreshToken refreshToken = RefreshToken.issue(7L, FIRST);
        refreshToken.logout(NOW);

        assertThatThrownBy(() -> refreshToken.reissue(SECOND))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
            );
        assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(FIRST);
        assertThat(refreshToken.getPreviousRefreshTokenHash()).isNull();
    }

    @Covers("20:AC-3")
    @Test
    void 해지한_로그인은_재발급하지_못하고_해지한_시각이_남는다() {
        RefreshToken refreshToken = RefreshToken.issue(7L, FIRST);

        refreshToken.revoke(NOW);

        assertThat(refreshToken.getDeletedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> refreshToken.reissue(SECOND))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
            );
    }

    @Covers("R-AUTH-5")
    @Test
    void 로그아웃하면_로그인이_끝난_시각이_남는다() {
        RefreshToken refreshToken = RefreshToken.issue(7L, FIRST);

        refreshToken.logout(NOW);

        assertThat(refreshToken.isDeleted()).isTrue();
        assertThat(refreshToken.getDeletedAt()).isEqualTo(NOW);
    }

}
