package com.yakmeogeotgae.auth.external;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Apple 연동 설정. {@code clientIds}는 ID 토큰의 대상으로 받을 앱 ID(iOS의 번들 ID, Android의 Services ID)의 목록이다. 환경 변수
 * {@code APPLE_CLIENT_IDS}에서 쉼표로 나눠 받는다. {@code teamId}, {@code keyId}, {@code privateKey}는 Apple 토큰을 해지할 때 쓰는 클라이언트
 * 시크릿의 서명 정보다. 환경 변수 {@code APPLE_TEAM_ID}, {@code APPLE_KEY_ID}, {@code APPLE_PRIVATE_KEY}(키의 {@code .p8} 파일 내용)에서
 * 받는다. 값이 없거나 비었거나 개인 키를 읽지 못하면 앱이 시작하지 못한다.
 */
@ConfigurationProperties("apple")
public record AppleProperties(
    List<String> clientIds,
    String teamId,
    String keyId,
    String privateKey,
    @DefaultValue("https://appleid.apple.com")
    String apiBaseUrl,
    @DefaultValue("3s")
    Duration timeout
) {

    private static final String PEM_MARKER = "-----(BEGIN|END) PRIVATE KEY-----";
    private static final int P256_BITS = 256;

    public AppleProperties {
        if (clientIds == null || clientIds.stream().allMatch(String::isBlank)) {
            throw new IllegalArgumentException("apple.client-ids(APPLE_CLIENT_IDS)가 필요합니다.");
        }
        clientIds = clientIds.stream().filter(clientId -> !clientId.isBlank()).toList();
        requireText(teamId, "apple.team-id(APPLE_TEAM_ID)");
        requireText(keyId, "apple.key-id(APPLE_KEY_ID)");
        requireText(privateKey, "apple.private-key(APPLE_PRIVATE_KEY)");
        readPrivateKey(privateKey);
    }

    /** 클라이언트 시크릿을 서명하는 EC 개인 키. */
    public PrivateKey signingKey() {
        return readPrivateKey(privateKey);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + "가 필요합니다.");
        }
    }

    // 원인 예외를 남기지 않는다. 키의 내용이 메시지에 들어갈 수 있다.
    // 클라이언트 시크릿은 ES256이라 P-256 키만 받는다. 다른 곡선이면 탈퇴할 때 서명이 실패한다.
    private static PrivateKey readPrivateKey(String p8File) {
        PrivateKey key;
        try {
            byte[] der = Base64.getDecoder().decode(p8File.replaceAll(PEM_MARKER, "").replaceAll("\\s", ""));
            key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            key = null;
        }
        if (!(key instanceof ECPrivateKey ecKey)
            || ecKey.getParams().getCurve().getField().getFieldSize() != P256_BITS) {
            throw new IllegalArgumentException("apple.private-key(APPLE_PRIVATE_KEY)를 P-256 EC 개인 키로 읽지 못합니다.");
        }

        return key;
    }

}
