package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.result.PushResult;
import java.util.List;

public interface PushClient {

    /** 기기마다 한 번 보낸다. 일부 기기에 보내지 못해도 나머지 기기에는 보낸다. */
    PushResult send(Notification notification, List<String> fcmTokens);

}
