package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenReader {

    private final RefreshTokenRepository refreshTokenRepository;

    /**
     * 액세스 토큰이 유효해도 로그아웃했거나 해지한 로그인일 수 있다. 로그아웃과 겹치면 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. 트랜잭션 안에서 부른다.
     */
    public RefreshToken findLoggedIn(Long refreshTokenId) {
        return refreshTokenRepository.findForUpdateByIdAndStatus(refreshTokenId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED));
    }

}
