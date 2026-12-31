package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.FakePushClient;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class NudgeNotifierTest {

    private final NudgeNotifier nudgeNotifier;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final FakePushClient pushClient;
    private final AsyncTasks asyncTasks;
    private final MemberRepository memberRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Covers({"196:AC-2", "196:AC-4"})
    @Test
    void 잔소리를_알리면_고른_구성원의_모든_기기로_가고_고르지_않은_구성원과_보낸_회원에게는_가지_않는다() {
        var sisterId = signUp("누나", "sister-phone");
        var fatherId = signUp("아빠", "father-phone", "father-tablet");
        var familyId = familyManager.create(sisterId, "우리 가족").getId();
        familyMemberManager.join(familyId, fatherId);
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var scheduledAt = LocalDateTime.of(2026, 12, 17, 8, 0);
        var dose = new DoseToNudge(41L, familyId, scheduledAt, "콩이", false, null);

        nudgeNotifier.notifyNudge(dose, sisterId, NewNudge.of(List.of(fatherId), NudgePhrase.TAKE_CARE));

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement().satisfies(push -> {
            assertThat(push.notification()).isEqualTo(
                Notification.nudge(familyId, "우리 가족", "누나", NudgePhrase.TAKE_CARE, "콩이", scheduledAt, 41L)
            );
            assertThat(push.fcmTokens()).containsExactlyInAnyOrder("father-phone", "father-tablet");
        });
    }

    private Long signUp(String nickname, String... fcmTokens) {
        var memberId = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .create()
        ).getId();
        for (String fcmToken : fcmTokens) {
            var login = refreshTokenRepository
                .saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash("login-of-" + fcmToken)));
            deviceTokenRepository.saveAndFlush(DeviceToken.register(login.getId(), fcmToken));
        }

        return memberId;
    }

}
