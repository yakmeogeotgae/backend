package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** FCM의 응답을 기다리는 동안 트랜잭션이 열려 있지 않게, 트랜잭션 밖에서 부른다. */
@Component
@RequiredArgsConstructor
public class NotificationSender {

    private final DeviceTokenRepository deviceTokenRepository;
    private final PushClient pushClient;
    private final DeviceTokenManager deviceTokenManager;

    public void send(List<Long> memberIds, Notification notification) {
        List<String> fcmTokens = deviceTokenRepository.findFcmTokensByMemberIds(memberIds);
        if (fcmTokens.isEmpty()) {
            return;
        }

        List<String> unusableTokens = pushClient.send(notification, fcmTokens);
        if (unusableTokens.isEmpty()) {
            return;
        }

        deviceTokenManager.deleteUnusable(unusableTokens);
    }

}
