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

/** 기기 하나의 로그인을 잇는 리프레시 토큰. 원문이 아닌 해시만 저장한다. */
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
        validate(memberId, refreshTokenHash);

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.memberId = memberId;
        refreshToken.refreshTokenHash = refreshTokenHash;

        return refreshToken;
    }

    /** 새 토큰으로 바꾸고 앞의 것을 직전의 것으로 남긴다. 로그아웃하거나 해지한 로그인은 거절한다. */
    public void reissue(String refreshTokenHash) {
        if (isDeleted()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
        validate(memberId, refreshTokenHash);

        this.previousRefreshTokenHash = this.refreshTokenHash;
        this.refreshTokenHash = refreshTokenHash;
    }

    public void logout(LocalDateTime now) {
        delete(now);
    }

    /** 이 로그인을 더 쓸 수 없게 한다. 회원이 탈퇴할 때 모든 로그인을 해지한다. */
    public void revoke(LocalDateTime now) {
        delete(now);
    }

    private static void validate(Long memberId, String refreshTokenHash) {
        requireNonNull(memberId, "memberId");
        requireNonNull(refreshTokenHash, "refreshTokenHash");
    }

}
