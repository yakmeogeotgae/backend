package com.yakmeogeotgae.auth.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 로그인 한 번으로 시작해 끝날 때까지 이어지는 상태. 리프레시 토큰은 원문이 아닌 해시만 저장한다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class DeviceLogin extends BaseEntity {

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    public static DeviceLogin start(Long memberId, String refreshTokenHash) {
        validate(memberId, refreshTokenHash);

        DeviceLogin deviceLogin = new DeviceLogin();

        deviceLogin.memberId = memberId;
        deviceLogin.refreshTokenHash = refreshTokenHash;

        return deviceLogin;
    }

    private static void validate(Long memberId, String refreshTokenHash) {
        requireNonNull(memberId, "memberId");
        requireNonNull(refreshTokenHash, "refreshTokenHash");
    }

}
