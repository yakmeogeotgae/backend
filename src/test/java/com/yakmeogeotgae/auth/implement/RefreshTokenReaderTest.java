package com.yakmeogeotgae.auth.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** 쓰기 잠금으로 읽어 트랜잭션 안에서 부른다. */
@IntegrationTest
@RequiredArgsConstructor
class RefreshTokenReaderTest {

    private final RefreshTokenReader refreshTokenReader;
    private final RefreshTokenManager refreshTokenManager;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;
    private final TransactionTemplate transactionTemplate;

    @Covers({"193:AC-10", "R-NOTI-3"})
    @Test
    void 로그아웃한_로그인은_로그인이_필요하다고_거절한다() {
        var login = refreshTokenManager.issue(MemberFixture.saveMember(memberRepository).getId());
        var loginId = refreshTokenRepository.findAll().getFirst().getId();
        refreshTokenManager.logout(login.refreshToken());

        assertRejected(() -> findLoggedIn(loginId), ErrorCode.DEFAULT_UNAUTHENTICATED);
    }

    @Covers("193:AC-10")
    @Test
    void 탈퇴로_해지한_로그인은_로그인이_필요하다고_거절한다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        refreshTokenManager.issue(memberId);
        var loginId = refreshTokenRepository.findAll().getFirst().getId();
        refreshTokenManager.revokeAll(memberId);

        assertRejected(() -> findLoggedIn(loginId), ErrorCode.DEFAULT_UNAUTHENTICATED);
    }

    private RefreshToken findLoggedIn(Long refreshTokenId) {
        return transactionTemplate.execute(status -> refreshTokenReader.findLoggedIn(refreshTokenId));
    }

}
