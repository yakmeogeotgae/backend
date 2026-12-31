package com.yakmeogeotgae.notification.external;

import com.google.auth.oauth2.ServiceAccountCredentials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code credentials}는 Firebase 서비스 계정 키 JSON 파일의 내용이다. */
@ConfigurationProperties("firebase")
public record FirebaseProperties(
    String credentials,
    @DefaultValue("3s")
    Duration timeout
) {

    public FirebaseProperties {
        if (credentials == null || credentials.isBlank()) {
            throw new IllegalArgumentException("firebase.credentials(FIREBASE_CREDENTIALS)가 필요합니다.");
        }
        readServiceAccount(credentials);
    }

    public ServiceAccountCredentials serviceAccount() {
        return readServiceAccount(credentials);
    }

    // 원인 예외를 남기지 않는다. 키의 내용이 메시지에 들어갈 수 있다.
    private static ServiceAccountCredentials readServiceAccount(String json) {
        ServiceAccountCredentials serviceAccount;
        try {
            serviceAccount = ServiceAccountCredentials
                .fromStream(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException | RuntimeException e) {
            serviceAccount = null;
        }
        if (serviceAccount == null || serviceAccount.getProjectId() == null) {
            throw new IllegalArgumentException("firebase.credentials(FIREBASE_CREDENTIALS)를 서비스 계정 키로 읽지 못합니다.");
        }

        return serviceAccount;
    }

}
