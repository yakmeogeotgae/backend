package com.yakmeogeotgae.auth.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 기기 하나의 로그인을 잇는 리프레시 토큰. 원문이 아닌 해시만 저장한다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class RefreshToken extends BaseEntity {

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    public static RefreshToken issue(Long memberId, String refreshTokenHash) {
        validate(memberId, refreshTokenHash);

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.memberId = memberId;
        refreshToken.refreshTokenHash = refreshTokenHash;

        return refreshToken;
    }

    private static void validate(Long memberId, String refreshTokenHash) {
        requireNonNull(memberId, "memberId");
        requireNonNull(refreshTokenHash, "refreshTokenHash");
    }

}
