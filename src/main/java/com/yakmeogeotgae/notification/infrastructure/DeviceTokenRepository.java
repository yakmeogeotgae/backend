package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.notification.domain.DeviceToken;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * 삭제를 메서드 이름으로 만들지 않고 쿼리로 쓴다. 메서드 이름으로 만든 삭제는 행을 읽어 두고 나중에 지운다. 그러면 다시 등록할 때 저장이 먼저 실행돼 유일 제약에 걸리고, 그사이 다른 요청이 지운
 * 행이면 로그아웃이 실패한다.
 */
public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    /** 로그인이 끝나면 기기 토큰의 행을 지워, 남은 행은 모두 끝나지 않은 로그인의 것이다. */
    @Query("""
        SELECT deviceToken.fcmToken FROM DeviceToken deviceToken
        JOIN RefreshToken refreshToken ON refreshToken.id = deviceToken.refreshTokenId
        WHERE refreshToken.memberId IN :memberIds
        """)
    List<String> findFcmTokensByMemberIds(List<Long> memberIds);

    @Modifying
    @Query("""
        DELETE FROM DeviceToken deviceToken
        WHERE deviceToken.refreshTokenId = :refreshTokenId
           OR deviceToken.fcmToken = :fcmToken
        """)
    void deleteAllByRefreshTokenIdOrFcmToken(Long refreshTokenId, String fcmToken);

    @Modifying
    @Query("""
        DELETE FROM DeviceToken deviceToken
        WHERE deviceToken.refreshTokenId = :refreshTokenId
        """)
    void deleteByRefreshTokenId(Long refreshTokenId);

    @Modifying
    @Query("""
        DELETE FROM DeviceToken deviceToken
        WHERE deviceToken.fcmToken IN :fcmTokens
        """)
    void deleteAllByFcmTokens(List<String> fcmTokens);

}
