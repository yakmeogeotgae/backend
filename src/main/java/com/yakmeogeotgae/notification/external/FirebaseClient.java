package com.yakmeogeotgae.notification.external;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.result.PushResult;
import com.yakmeogeotgae.notification.implement.PushClient;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class FirebaseClient implements PushClient {

    private final FirebaseMessaging firebaseMessaging;

    @Autowired
    public FirebaseClient(FirebaseProperties properties) {
        this(optionsOf(properties).build());
    }

    /** SDK가 FCM의 주소를 바꾸지 못하게 해, 테스트는 전송 부분을 바꿔 가짜 서버로 보낸다. */
    FirebaseClient(FirebaseOptions options) {
        FirebaseApp firebaseApp = FirebaseApp.initializeApp(options);

        this.firebaseMessaging = FirebaseMessaging.getInstance(firebaseApp);
    }

    static FirebaseOptions.Builder optionsOf(FirebaseProperties properties) {
        int timeoutMillis = Math.toIntExact(properties.timeout().toMillis());

        return FirebaseOptions.builder()
            .setCredentials(properties.serviceAccount())
            .setConnectTimeout(timeoutMillis)
            .setReadTimeout(timeoutMillis);
    }

    @Override
    public PushResult send(Notification notification, List<String> fcmTokens) {
        MulticastMessage message = MulticastMessage.builder()
            .setNotification(
                com.google.firebase.messaging.Notification.builder()
                    .setTitle(notification.title())
                    .setBody(notification.body())
                    .build()
            )
            .setAndroidConfig(
                // 보통 우선순위의 알림은 잠든 휴대폰에 늦게 간다. 적지 않았을 때의 기본값은 Firebase의 문서마다 다르다.
                AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .build()
            )
            .setApnsConfig(
                // iPhone은 소리를 적지 않은 알림을 소리 없이 띄운다. Android의 소리는 앱의 알림 채널이 정한다.
                ApnsConfig.builder()
                    .setAps(
                        Aps.builder()
                            .setSound("default")
                            .build()
                    )
                    .build()
            )
            .putAllData(dataOf(notification))
            .addAllTokens(fcmTokens)
            .build();

        BatchResponse batchResponse = sendEach(message);
        // 응답은 보낸 기기 토큰과 순서가 같다.
        List<SendResponse> responses = batchResponse.getResponses();
        logFailures(notification, responses);

        List<String> unusableTokens = IntStream.range(0, responses.size())
            .filter(index -> isUnregistered(responses.get(index)))
            .mapToObj(fcmTokens::get)
            .toList();

        return PushResult.of(batchResponse.getSuccessCount(), unusableTokens);
    }

    private static Map<String, String> dataOf(Notification notification) {
        Map<String, String> data = new HashMap<>();
        data.put("type", notification.type().name());
        data.put("familyId", notification.familyId().toString());
        if (notification.scheduledAt() != null) {
            // toString()은 0초를 빼고 쓴다.
            data.put("scheduledAt", notification.scheduledAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        }
        if (notification.doseId() != null) {
            data.put("doseId", notification.doseId().toString());
        }

        return data;
    }

    /** 기기마다의 실패는 예외가 아니라 응답으로 온다. */
    private BatchResponse sendEach(MulticastMessage message) {
        try {
            return firebaseMessaging.sendEachForMulticast(message);
        } catch (FirebaseMessagingException e) {
            throw new IllegalStateException("FCM 발송을 마치지 못했습니다.", e);
        }
    }

    /** 예외의 메시지는 남기지 않는다. FCM의 응답에 기기 토큰이 들어갈 수 있다. */
    private void logFailures(Notification notification, List<SendResponse> responses) {
        Map<String, Long> failures = responses.stream()
            .filter(response -> !response.isSuccessful())
            .collect(Collectors.groupingBy(FirebaseClient::errorCodeOf, TreeMap::new, Collectors.counting()));

        if (failures.isEmpty()) {
            return;
        }

        log.warn(
            "[FirebaseClient] 알림 발송 실패 - type={}, familyId={}, failures={}",
            notification.type(),
            notification.familyId(),
            failures
        );
    }

    private static boolean isUnregistered(SendResponse response) {
        return !response.isSuccessful()
            && response.getException().getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED;
    }

    /** FCM의 오류 코드는 FCM이 답했을 때만 있다. */
    private static String errorCodeOf(SendResponse response) {
        FirebaseMessagingException exception = response.getException();
        MessagingErrorCode messagingErrorCode = exception.getMessagingErrorCode();

        return messagingErrorCode == null ? exception.getErrorCode().name() : messagingErrorCode.name();
    }

}
