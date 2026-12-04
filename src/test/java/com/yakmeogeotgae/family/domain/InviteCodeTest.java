package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class InviteCodeTest {

    private static final Long FAMILY_ID = 3L;
    private static final LocalDateTime ISSUED_AT = LocalDateTime.of(2026, 12, 4, 15, 20, 0);
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 5, 15, 20, 0);

    @Covers("60:AC-1")
    @Test
    void 초대_코드를_발급하면_받은_가족과_코드를_가지고_발급한_시각의_24시간_뒤에_만료된다() {
        InviteCode inviteCode = InviteCode.issue(FAMILY_ID, "A1B2C3", ISSUED_AT);

        assertThat(inviteCode.getFamilyId()).isEqualTo(FAMILY_ID);
        assertThat(inviteCode.getCode()).isEqualTo("A1B2C3");
        assertThat(inviteCode.getExpiresAt()).isEqualTo(EXPIRES_AT);
    }

    @Covers({"60:AC-2", "R-FAMILY-4"})
    @Test
    void 다시_발급하면_새_코드만_남고_다시_발급한_시각의_24시간_뒤에_만료된다() {
        InviteCode inviteCode = InviteCode.issue(FAMILY_ID, "A1B2C3", ISSUED_AT);
        LocalDateTime reissuedAt = LocalDateTime.of(2026, 12, 5, 9, 0, 0);

        inviteCode.reissue("X9Y8Z7", reissuedAt);

        assertThat(inviteCode.getCode()).isEqualTo("X9Y8Z7");
        assertThat(inviteCode.getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 12, 6, 9, 0, 0));
    }

    @Covers("61:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"a1b2c3", "a1B2c3", "A1B2C3"})
    void 입력한_코드는_대문자와_소문자를_구분하지_않고_대문자_코드가_된다(String entered) {
        assertThat(InviteCode.normalize(entered)).isEqualTo("A1B2C3");
    }

    @Covers({"60:AC-4", "R-FAMILY-5"})
    @ParameterizedTest
    @CsvSource({
        "2026-12-05T15:19:59, true",
        "2026-12-05T15:20:00, false",
        "2026-12-05T15:20:01, false"
    })
    void 초대_코드는_만료_시각_전에만_쓸_수_있다(LocalDateTime now, boolean usable) {
        InviteCode inviteCode = InviteCode.issue(FAMILY_ID, "A1B2C3", ISSUED_AT);

        assertThat(inviteCode.isUsable(now)).isEqualTo(usable);
    }

}
