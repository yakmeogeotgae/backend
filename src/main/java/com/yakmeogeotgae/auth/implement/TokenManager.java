package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshTokenEnded;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class TokenManager {

    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenIssuer tokenIssuer;
    private final ApplicationEventPublisher eventPublisher;

    public TokenResponse issue(Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        String accessToken = tokenIssuer.issueAccessToken(memberId, now);
        String refreshToken = tokenIssuer.issueRefreshToken(memberId, now);

        refreshTokenRepository.save(RefreshToken.issue(memberId, TokenHasher.hash(refreshToken)));

        return TokenResponse.of(accessToken, refreshToken);
    }

    /** 로그인의 행을 쓰기 잠금으로 읽어, 같은 로그인의 요청이 겹치면 뒤의 요청은 앞의 요청이 교체하거나 끝낸 결과를 본다. */
    @Transactional
    public TokenResponse reissue(String refreshToken) {
        RefreshToken saved = refreshTokenRepository.findForUpdateByRefreshTokenHash(TokenHasher.hash(refreshToken))
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED));
        LocalDateTime now = LocalDateTime.now();
        String accessToken = tokenIssuer.issueAccessToken(saved.getMemberId(), now);
        String newRefreshToken = tokenIssuer.issueRefreshToken(saved.getMemberId(), now);

        saved.reissue(TokenHasher.hash(newRefreshToken));

        return TokenResponse.of(accessToken, newRefreshToken);
    }

    /** 행은 재발급과 같이 쓰기 잠금으로 읽어, 해지하는 동안 온 재발급은 해지한 결과를 본다. */
    @Transactional
    public void revokeAll(Long memberId) {
        LocalDateTime now = LocalDateTime.now();

        refreshTokenRepository.findForUpdateByMemberIdAndStatus(memberId, EntityStatus.ACTIVE)
            .forEach(saved -> {
                saved.revoke(now);
                eventPublisher.publishEvent(new RefreshTokenEnded(saved.getId()));
            });
    }

    /** 만료된 토큰으로도 끝내도록 서명과 만료는 확인하지 않는다. 행은 재발급과 같이 쓰기 잠금으로 읽는다. */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepository.findForUpdateByCurrentOrPreviousHash(TokenHasher.hash(refreshToken))
            .filter(RefreshToken::isActive)
            .ifPresent(saved -> {
                saved.logout(LocalDateTime.now());
                eventPublisher.publishEvent(new RefreshTokenEnded(saved.getId()));
                log.info(
                    "[TokenManager] 로그아웃 - memberId={}, refreshTokenId={}",
                    saved.getMemberId(),
                    saved.getId()
                );
            });
    }

}
