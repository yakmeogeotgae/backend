package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForUpdateByIdAndStatus(Long id, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<RefreshToken> findForUpdateByMemberIdAndStatus(Long memberId, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForUpdateByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForUpdateByRefreshTokenHashOrPreviousRefreshTokenHash(
        String refreshTokenHash,
        String previousRefreshTokenHash
    );

}
