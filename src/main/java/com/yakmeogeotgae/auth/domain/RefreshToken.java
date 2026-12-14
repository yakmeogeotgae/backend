package com.yakmeogeotgae.auth.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 기기 하나의 로그인을 잇는 리프레시 토큰. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class RefreshToken extends BaseEntity {

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    @Column(unique = true, length = 64)
    private String previousRefreshTokenHash;

    public static RefreshToken issue(Long memberId, String refreshTokenHash) {
        RefreshToken refreshToken = new RefreshToken();

        refreshToken.memberId = requireNonNull(memberId, "memberId");
        refreshToken.refreshTokenHash = requireNonNull(refreshTokenHash, "refreshTokenHash");

        return refreshToken;
    }

    public void reissue(String refreshTokenHash) {
        if (isDeleted()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
        requireNonNull(refreshTokenHash, "refreshTokenHash");

        this.previousRefreshTokenHash = this.refreshTokenHash;
        this.refreshTokenHash = refreshTokenHash;
    }

    public void logout(LocalDateTime now) {
        delete(now);
    }

    public void revoke(LocalDateTime now) {
        delete(now);
    }

}
