package com.yakmeogeotgae.notification.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class DeviceTokenManagerTest {

    private final DeviceTokenManager deviceTokenManager;
    private final RefreshTokenManager refreshTokenManager;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;

    @Covers({"193:AC-1", "193:AC-4"})
    @Test
    void 두_기기에서_기기_토큰을_등록하면_로그인마다_저장된다() {
        var memberId = signUp();
        var phone = login(memberId, "phone");
        var tablet = login(memberId, "tablet");

        deviceTokenManager.register("phone", "phone-token");
        deviceTokenManager.register("tablet", "tablet-token");

        assertThat(deviceTokenRepository.findAll())
            .extracting(DeviceToken::getRefreshTokenId, DeviceToken::getFcmToken)
            .containsExactlyInAnyOrder(tuple(phone, "phone-token"), tuple(tablet, "tablet-token"));
    }

    @Covers("193:AC-2")
    @Test
    void 등록한_로그인에서_다른_기기_토큰을_등록하면_새_기기_토큰만_남는다() {
        var phone = login(signUp(), "phone");
        deviceTokenManager.register("phone", "old-token");

        deviceTokenManager.register("phone", "new-token");

        assertOnlyRegistered(phone, "new-token");
    }

    @Covers("193:AC-3")
    @Test
    void 등록한_로그인에서_같은_기기_토큰을_다시_등록해도_등록은_하나다() {
        var phone = login(signUp(), "phone");
        deviceTokenManager.register("phone", "phone-token");

        deviceTokenManager.register("phone", "phone-token");

        assertOnlyRegistered(phone, "phone-token");
    }

    @Covers({"193:AC-5", "R-NOTI-9"})
    @Test
    void 다른_회원의_로그인에_등록된_기기_토큰을_등록하면_지금_로그인에만_남는다() {
        login(signUp(), "before");
        var now = login(signUp(), "now");
        deviceTokenManager.register("before", "phone-token");

        deviceTokenManager.register("now", "phone-token");

        assertOnlyRegistered(now, "phone-token");
    }

    @Covers({"193:AC-5", "R-NOTI-9"})
    @Test
    void 같은_회원의_다른_로그인에_등록된_기기_토큰을_등록하면_지금_로그인에만_남는다() {
        var memberId = signUp();
        login(memberId, "before");
        var now = login(memberId, "now");
        deviceTokenManager.register("before", "phone-token");

        deviceTokenManager.register("now", "phone-token");

        assertOnlyRegistered(now, "phone-token");
    }

    @Covers({"193:AC-10", "R-NOTI-3"})
    @Test
    void 로그아웃한_로그인에서_등록하면_거절하고_저장하지_않는다() {
        login(signUp(), "phone");
        refreshTokenManager.logout("phone");

        assertRejectedWithoutSaving("phone");
    }

    @Covers("193:AC-10")
    @Test
    void 탈퇴로_해지한_로그인에서_등록하면_거절하고_저장하지_않는다() {
        var memberId = signUp();
        login(memberId, "phone");
        refreshTokenManager.revokeAll(memberId);

        assertRejectedWithoutSaving("phone");
    }

    @Covers("193:AC-12")
    @Test
    void 재발급에_이미_쓴_리프레시_토큰으로_등록하면_거절하고_저장하지_않는다() {
        login(signUp(), "phone");
        refreshTokenManager.reissue("phone");

        assertRejectedWithoutSaving("phone");
    }

    @Covers({"193:AC-6", "R-NOTI-10"})
    @Test
    void 한_기기에서_로그아웃하면_그_로그인의_등록만_지운다() {
        var memberId = signUp();
        login(memberId, "phone");
        var tablet = login(memberId, "tablet");
        deviceTokenManager.register("phone", "phone-token");
        deviceTokenManager.register("tablet", "tablet-token");

        refreshTokenManager.logout("phone");

        assertOnlyRegistered(tablet, "tablet-token");
    }

    @Covers({"193:AC-7", "R-NOTI-10"})
    @Test
    void 회원의_로그인을_모두_해지하면_그_회원의_등록을_모두_지우고_다른_회원의_등록은_남는다() {
        var memberId = signUp();
        var other = login(signUp(), "other");
        login(memberId, "phone");
        login(memberId, "tablet");
        deviceTokenManager.register("phone", "phone-token");
        deviceTokenManager.register("tablet", "tablet-token");
        deviceTokenManager.register("other", "other-token");

        refreshTokenManager.revokeAll(memberId);

        assertOnlyRegistered(other, "other-token");
    }

    @Covers("193:AC-8")
    @Test
    void 토큰을_재발급해도_등록이_남는다() {
        var phone = login(signUp(), "phone");
        deviceTokenManager.register("phone", "phone-token");

        refreshTokenManager.reissue("phone");

        assertOnlyRegistered(phone, "phone-token");
    }

    private Long signUp() {
        return MemberFixture.saveMember(memberRepository).getId();
    }

    private Long login(Long memberId, String refreshToken) {
        return refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(refreshToken)))
            .getId();
    }

    private void assertRejectedWithoutSaving(String refreshToken) {
        assertRejected(
            () -> deviceTokenManager.register(refreshToken, "phone-token"),
            ErrorCode.DEFAULT_UNAUTHENTICATED
        );
        assertThat(deviceTokenRepository.findAll()).isEmpty();
    }

    private void assertOnlyRegistered(Long refreshTokenId, String fcmToken) {
        assertThat(deviceTokenRepository.findAll())
            .extracting(DeviceToken::getRefreshTokenId, DeviceToken::getFcmToken)
            .containsExactly(tuple(refreshTokenId, fcmToken));
    }

}
