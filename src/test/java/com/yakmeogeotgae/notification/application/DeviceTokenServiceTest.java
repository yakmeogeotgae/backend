package com.yakmeogeotgae.notification.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.dto.command.LogoutRefreshToken;
import com.yakmeogeotgae.auth.dto.command.ReissueRefreshToken;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import com.yakmeogeotgae.notification.implement.DeviceTokenManager;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@RequiredArgsConstructor
class DeviceTokenServiceTest {

    private final DeviceTokenService deviceTokenService;
    private final DeviceTokenManager deviceTokenManager;
    private final AuthService authService;
    private final RefreshTokenManager refreshTokenManager;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;
    private final JwtProperties jwtProperties;
    private final TransactionTemplate transactionTemplate;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    @Covers("193:AC-9")
    @Test
    void 리프레시_토큰이_만료되어_재발급하지_못해도_등록이_남는다() {
        var expired = expiredLogin();
        deviceTokenManager.register(expired, "phone-token");

        assertRejected(
            () -> authService.reissue(ReissueRefreshToken.from(expired)),
            ErrorCode.DEFAULT_UNAUTHENTICATED
        );

        assertThat(deviceTokenRepository.findAll()).singleElement()
            .extracting(DeviceToken::getFcmToken)
            .isEqualTo("phone-token");
    }

    @Covers("193:AC-12")
    @Test
    void 만료된_리프레시_토큰으로_등록하면_거절하고_저장하지_않는다() {
        var expired = expiredLogin();

        assertRejected(() -> register(expired), ErrorCode.DEFAULT_UNAUTHENTICATED);

        assertThat(deviceTokenRepository.findAll()).isEmpty();
    }

    @Covers({"193:AC-11", "R-NOTI-10"})
    @Test
    void 등록이_로그인을_읽고_저장하기_전에_온_로그아웃은_등록이_끝난_뒤_그_등록을_지운다() throws Exception {
        var phone = login();

        var logout = sendBeforeCommit(() -> register(phone), () -> logout(phone));

        logout.get(10, TimeUnit.SECONDS);
        assertThat(deviceTokenRepository.findAll()).isEmpty();
    }

    @Covers({"193:AC-11", "R-NOTI-3"})
    @Test
    void 로그아웃이_로그인을_읽고_저장하기_전에_온_등록은_거절되고_등록은_남지_않는다() {
        var phone = login();

        var register = sendBeforeCommit(() -> logout(phone), () -> register(phone));

        assertThatThrownBy(() -> register.get(10, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .satisfies(e -> assertRejected(e.getCause(), ErrorCode.DEFAULT_UNAUTHENTICATED));
        assertThat(deviceTokenRepository.findAll()).isEmpty();
    }

    /** 앞의 요청이 저장하기 전에 뒤의 요청을 보낸다. 뒤의 요청은 앞의 저장을 기다려야 해서 대기 시간 안에 끝나지 않는다. 뒤의 요청이 늦게 시작해도 결과는 같다. */
    private Future<?> sendBeforeCommit(Runnable first, Runnable second) {
        return transactionTemplate.execute(status -> {
            first.run();
            Future<?> later = executor.submit(second);
            assertThatThrownBy(() -> later.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            return later;
        });
    }

    private String login() {
        return refreshTokenManager.issue(MemberFixture.saveMember(memberRepository).getId()).refreshToken();
    }

    private String expiredLogin() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var fifteenDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(15)), ZoneId.of("Asia/Seoul"));
        var expired = new TokenIssuer(jwtProperties, fifteenDaysAgo).issueRefreshToken(memberId);
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(expired)));

        return expired;
    }

    private void register(String refreshToken) {
        deviceTokenService.registerDeviceToken(RegisterDeviceToken.of(refreshToken, "phone-token"));
    }

    private void logout(String refreshToken) {
        authService.logout(LogoutRefreshToken.from(refreshToken));
    }

}
