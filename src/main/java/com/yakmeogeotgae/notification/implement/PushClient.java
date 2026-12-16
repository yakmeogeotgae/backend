package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.domain.Notification;
import java.util.List;

public interface PushClient {

    /**
     * 기기마다 한 번 보낸다. 일부 기기에 보내지 못해도 나머지 기기에는 보낸다.
     *
     * @return 더는 쓸 수 없어 등록을 지워야 하는 기기 토큰
     */
    List<String> send(Notification notification, List<String> fcmTokens);

}
