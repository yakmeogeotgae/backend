package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

}
