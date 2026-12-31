package com.yakmeogeotgae.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@IntegrationTest
@RequiredArgsConstructor
class DeviceTokenRepositoryTest {

    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;

    @Covers("193:AC-2")
    @Test
    void 한_로그인에_기기_토큰을_둘_저장하면_거절한다() {
        var loginId = login("phone");
        deviceTokenRepository.saveAndFlush(DeviceToken.register(loginId, "device-token-1"));

        assertThatThrownBy(
            () -> deviceTokenRepository.saveAndFlush(DeviceToken.register(loginId, "device-token-2"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Covers("R-NOTI-9")
    @Test
    void 같은_기기_토큰을_두_로그인에_저장하면_거절한다() {
        var loginId = login("phone");
        var otherLoginId = login("tablet");
        deviceTokenRepository.saveAndFlush(DeviceToken.register(loginId, "device-token-1"));

        assertThatThrownBy(
            () -> deviceTokenRepository.saveAndFlush(DeviceToken.register(otherLoginId, "device-token-1"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Long login(String refreshToken) {
        var memberId = MemberFixture.saveMember(memberRepository).getId();

        return refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(refreshToken)))
            .getId();
    }

}
