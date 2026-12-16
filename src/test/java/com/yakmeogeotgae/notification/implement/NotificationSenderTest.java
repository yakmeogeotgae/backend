package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.FakePushClient;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class NotificationSenderTest {

    private static final Notification NOTIFICATION = Notification.doseGiven(3L, "우리 가족", "누나", "콩이", "넥스가드");

    private final NotificationSender notificationSender;
    private final FakePushClient pushClient;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;

    @Covers("194:AC-2")
    @Test
    void 회원들에게_보내면_그_회원들이_로그인한_모든_기기로_가고_다른_회원의_기기로는_가지_않는다() {
        var motherId = signUp();
        var fatherId = signUp();
        registerDevice(motherId, "mother-phone");
        registerDevice(motherId, "mother-tablet");
        registerDevice(fatherId, "father-phone");
        registerDevice(signUp(), "other-phone");

        notificationSender.send(List.of(motherId, fatherId), NOTIFICATION);

        assertThat(pushClient.pushes()).singleElement().satisfies(push -> {
            assertThat(push.notification()).isEqualTo(NOTIFICATION);
            assertThat(push.fcmTokens())
                .containsExactlyInAnyOrder("mother-phone", "mother-tablet", "father-phone");
        });
    }

    @Covers("194:AC-9")
    @Test
    void 받을_기기가_하나도_없으면_FCM을_부르지_않는다() {
        var motherId = signUp();

        notificationSender.send(List.of(motherId), NOTIFICATION);

        assertThat(pushClient.pushes()).isEmpty();
    }

    @Covers({"194:AC-12", "194:AC-13", "R-NOTI-11"})
    @Test
    void FCM이_더는_쓸_수_없다고_답한_기기_토큰의_등록만_지운다() {
        var motherId = signUp();
        registerDevice(motherId, "old-phone");
        registerDevice(motherId, "new-phone");
        pushClient.expire("old-phone");

        notificationSender.send(List.of(motherId), NOTIFICATION);

        assertThat(deviceTokenRepository.findAll()).extracting(DeviceToken::getFcmToken)
            .containsExactly("new-phone");
    }

    private Long signUp() {
        return MemberFixture.saveMember(memberRepository).getId();
    }

    private void registerDevice(Long memberId, String fcmToken) {
        var login = refreshTokenRepository
            .saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash("login-of-" + fcmToken)));

        deviceTokenRepository.saveAndFlush(DeviceToken.register(login.getId(), fcmToken));
    }

}
