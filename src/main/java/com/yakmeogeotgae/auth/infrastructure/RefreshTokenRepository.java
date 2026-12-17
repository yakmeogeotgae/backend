package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<RefreshToken> findForUpdateByMemberIdAndStatus(Long memberId, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForUpdateByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT refreshToken FROM RefreshToken refreshToken
        WHERE refreshToken.refreshTokenHash = :hash
           OR refreshToken.previousRefreshTokenHash = :hash
        """)
    Optional<RefreshToken> findForUpdateByCurrentOrPreviousHash(String hash);

}
