package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.result.PushResult;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** FCM의 응답을 기다리는 동안 트랜잭션이 열려 있지 않게, 트랜잭션 밖에서 부른다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSender {

    private final DeviceTokenRepository deviceTokenRepository;
    private final PushClient pushClient;
    private final DeviceTokenManager deviceTokenManager;

    public void send(List<Long> memberIds, Notification notification) {
        List<String> fcmTokens = deviceTokenRepository.findFcmTokensByMemberIds(memberIds);
        if (fcmTokens.isEmpty()) {
            logResult(notification, 0, 0, 0);
            return;
        }

        PushResult result = pushClient.send(notification, fcmTokens);
        List<String> unusableTokens = result.unusableTokens();
        if (!unusableTokens.isEmpty()) {
            deviceTokenManager.deleteUnusable(unusableTokens);
        }

        logResult(notification, fcmTokens.size(), result.successCount(), unusableTokens.size());
    }

    private static void logResult(Notification notification, int tokens, int successes, int deleted) {
        log.info(
            "[NotificationSender] 알림 발송 - type={}, familyId={}, tokens={}, successes={}, deleted={}",
            notification.type(),
            notification.familyId(),
            tokens,
            successes,
            deleted
        );
    }

}
