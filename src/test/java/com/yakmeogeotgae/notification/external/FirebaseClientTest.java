package com.yakmeogeotgae.notification.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.firebase.FirebaseApp;
import com.yakmeogeotgae.notification.FakeFcmServer;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.result.PushResult;
import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.json.JsonContent;

@ExtendWith(OutputCaptureExtension.class)
class FirebaseClientTest {

    private static final Notification NOTIFICATION = Notification.doseGiven(3L, "우리 가족", "누나", "콩이", "넥스가드");

    private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 12, 17, 8, 0);

    private FakeFcmServer fcm;

    @BeforeEach
    void startFcm() {
        fcm = new FakeFcmServer();
    }

    /** SDK는 앱을 이름마다 하나만 만들게 해, 만든 앱을 지워야 다음 테스트가 만든다. */
    @AfterEach
    void stopFcm() {
        FirebaseApp.getInstance().delete();
        fcm.close();
    }

    @Test
    void 알림을_보내면_FCM이_제목과_본문과_종류와_가족_id와_Android의_높은_우선순위와_iPhone의_기본_알림음을_받는다() {
        var result = client(Duration.ofSeconds(3)).send(NOTIFICATION, List.of("mother-phone"));

        assertThat(result).isEqualTo(PushResult.of(1, List.of()));
        assertThat(fcm.requests()).singleElement().satisfies(request -> {
            assertThat(request.authorization()).startsWith("Bearer ");
            assertThat(new JsonContent(request.body())).extractingPath("$.message")
                .isEqualTo(
                    Map.of(
                        "token",
                        "mother-phone",
                        "notification",
                        Map.of("title", "우리 가족", "body", "누나님께서 콩이의 약을 먹였어요 (넥스가드)"),
                        "data",
                        Map.of("type", "DOSE_GIVEN", "familyId", "3"),
                        "android",
                        Map.of("priority", "high"),
                        "apns",
                        Map.of("payload", Map.of("aps", Map.of("sound", "default")))
                    )
                );
        });
    }

    @Covers("195:AC-1")
    @Test
    void 먹일_복용이_하나인_알림을_보내면_FCM이_예정_시각과_복용_id도_문자열로_받는다() {
        var notification = Notification
            .doseDue(3L, "우리 가족", SCHEDULED_AT, 41L, "콩이", "넥스가드", BigDecimal.ONE, "정");

        client(Duration.ofSeconds(3)).send(notification, List.of("mother-phone"));

        assertThat(fcm.requests()).singleElement()
            .satisfies(
                request -> assertThat(new JsonContent(request.body())).extractingPath("$.message.data")
                    .isEqualTo(
                        Map.of(
                            "type",
                            "DOSE_DUE",
                            "familyId",
                            "3",
                            "scheduledAt",
                            "2026-12-17T08:00:00",
                            "doseId",
                            "41"
                        )
                    )
            );
    }

    @Covers({"195:AC-2", "195:AC-5"})
    @Test
    void 복용_여럿을_묶은_알림을_보내면_FCM이_받는_데이터에_복용_id가_없다() {
        var notification = Notification.dosesMissed(3L, "우리 가족", SCHEDULED_AT, 3);

        client(Duration.ofSeconds(3)).send(notification, List.of("mother-phone"));

        assertThat(fcm.requests()).singleElement()
            .satisfies(
                request -> assertThat(new JsonContent(request.body())).extractingPath("$.message.data")
                    .isEqualTo(Map.of("type", "DOSE_MISSED", "familyId", "3", "scheduledAt", "2026-12-17T08:00:00"))
            );
    }

    @Test
    void FCM이_더는_쓸_수_없다고_답한_기기_토큰만_돌려주고_다른_기기에는_보낸다(CapturedOutput output) {
        fcm.reject("old-phone", 404, "NOT_FOUND", "UNREGISTERED");

        var result = client(Duration.ofSeconds(3)).send(NOTIFICATION, List.of("old-phone", "mother-phone"));

        assertThat(result).isEqualTo(PushResult.of(1, List.of("old-phone")));
        assertThat(fcm.requests()).hasSize(2);
        assertThat(output).contains("UNREGISTERED=1").doesNotContain("old-phone");
    }

    @ParameterizedTest
    @CsvSource({
        "400, INVALID_ARGUMENT, INVALID_ARGUMENT",
        "500, INTERNAL, INTERNAL",
    })
    void FCM이_다른_오류로_답한_기기는_성공과_지울_기기_토큰에_없고_오류_코드와_수만_로그에_남긴다(
        int status,
        String code,
        String fcmErrorCode,
        CapturedOutput output
    ) {
        fcm.reject("phone-1", status, code, fcmErrorCode);
        fcm.reject("phone-2", status, code, fcmErrorCode);

        var result = client(Duration.ofSeconds(3)).send(NOTIFICATION, List.of("phone-1", "phone-2"));

        assertThat(result).isEqualTo(PushResult.of(0, List.of()));
        assertThat(output).contains("[FirebaseClient] 알림 발송 실패 - ")
            .contains(fcmErrorCode + "=2")
            .doesNotContain("phone-1", "phone-2");
    }

    @Test
    void FCM이_제한_시간_안에_답하지_않으면_기다리지_않고_로그를_남긴다(CapturedOutput output) {
        fcm.hang("mother-phone");

        var result = client(Duration.ofMillis(300)).send(NOTIFICATION, List.of("mother-phone"));

        assertThat(result).isEqualTo(PushResult.of(0, List.of()));
        assertThat(output).contains("[FirebaseClient] 알림 발송 실패 - ").doesNotContain("mother-phone");
    }

    private FirebaseClient client(Duration timeout) {
        var options = FirebaseClient.optionsOf(new FirebaseProperties(fcm.credentials(), timeout))
            .setHttpTransport(fcm.transport())
            .build();

        return new FirebaseClient(options);
    }

}
