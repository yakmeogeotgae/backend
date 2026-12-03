package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** 같은 로그인의 재발급과 로그아웃이 겹치는 경우. */
@IntegrationTest
@RequiredArgsConstructor
class AuthServiceTokenConcurrencyTest {

    private static final int THREADS = 8;

    private final AuthService authService;
    private final RefreshTokenManager refreshTokenManager;
    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TransactionTemplate transactionTemplate;
    private final ExecutorService executor = Executors.newFixedThreadPool(THREADS);

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    @Covers({"17:AC-12", "R-AUTH-5"})
    @Test
    void 재발급이_로그인을_읽고_저장하기_전에_온_로그아웃은_재발급이_끝난_뒤_로그인을_끝낸다() throws Exception {
        TokenResponse login = login();
        AtomicReference<TokenResponse> reissued = new AtomicReference<>();

        Future<?> logout = sendBeforeCommit(
            () -> reissued.set(refreshTokenManager.reissue(login.refreshToken())),
            () -> {
                logout(login.refreshToken());
                return null;
            }
        );

        logout.get(10, TimeUnit.SECONDS);
        assertLoggedOut(login.refreshToken(), reissued.get().refreshToken());
    }

    @Covers({"17:AC-12", "R-AUTH-5"})
    @Test
    void 로그아웃이_로그인을_읽고_저장하기_전에_온_재발급은_거절되고_로그인은_끝난다() {
        TokenResponse login = login();

        Future<?> reissue = sendBeforeCommit(
            () -> refreshTokenManager.logout(login.refreshToken()),
            () -> reissue(login.refreshToken())
        );

        assertThatThrownBy(() -> reissue.get(10, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .satisfies(e -> assertUnauthenticated(e.getCause()));
        assertLoggedOut(login.refreshToken());
    }

    @Covers({"17:AC-12", "R-AUTH-5"})
    @Test
    void 재발급과_로그아웃을_동시에_보내면_로그아웃은_성공하고_어느_토큰으로도_재발급하지_못한다() throws Exception {
        TokenResponse login = login();

        List<Future<Object>> results = sendTogether(
            List.of(
                () -> reissue(login.refreshToken()),
                () -> {
                    logout(login.refreshToken());
                    return null;
                }
            )
        );

        results.get(1).get(30, TimeUnit.SECONDS);
        List<String> tokens = new ArrayList<>(List.of(login.refreshToken()));
        try {
            tokens.add(((TokenResponse) results.get(0).get(30, TimeUnit.SECONDS)).refreshToken());
        } catch (ExecutionException e) {
            assertUnauthenticated(e.getCause());
        }
        assertLoggedOut(tokens.toArray(String[]::new));
    }

    @Covers({"17:AC-13", "R-AUTH-4"})
    @Test
    void 같은_리프레시_토큰의_재발급이_동시에_오면_하나만_성공하고_그_새_토큰으로_재발급한다() throws Exception {
        TokenResponse login = login();
        List<Callable<Object>> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            requests.add(() -> reissue(login.refreshToken()));
        }

        List<Future<Object>> results = sendTogether(requests);

        List<TokenResponse> succeeded = new ArrayList<>();
        for (Future<Object> result : results) {
            try {
                succeeded.add((TokenResponse) result.get(30, TimeUnit.SECONDS));
            } catch (ExecutionException e) {
                assertUnauthenticated(e.getCause());
            }
        }
        assertThat(succeeded).hasSize(1);
        assertThat(reissue(succeeded.getFirst().refreshToken()).refreshToken()).isNotBlank();
    }

    /**
     * 앞의 요청이 로그인의 행을 읽고 저장하기 전에 뒤의 요청을 보낸다. 뒤의 요청은 앞의 저장을 기다려야 해서 대기 시간 안에 끝나지 않는다. 뒤의 요청이 늦게 시작해도 결과는
     * 같다.
     */
    private Future<?> sendBeforeCommit(Runnable first, Callable<?> second) {
        return transactionTemplate.execute(status -> {
            first.run();
            Future<?> later = executor.submit(second);
            assertThatThrownBy(() -> later.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            return later;
        });
    }

    private List<Future<Object>> sendTogether(List<Callable<Object>> requests) throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> results = new ArrayList<>();
        for (Callable<Object> request : requests) {
            results.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                return request.call();
            }));
        }
        ready.await(10, TimeUnit.SECONDS);
        start.countDown();

        return results;
    }

    private TokenResponse login() {
        Long memberId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return refreshTokenManager.issue(memberId);
    }

    private TokenResponse reissue(String refreshToken) {
        return authService.reissue(ReissueRefreshToken.from(refreshToken));
    }

    private void logout(String refreshToken) {
        authService.logout(LogoutRefreshToken.from(refreshToken));
    }

    private void assertLoggedOut(String... refreshTokens) {
        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
        for (String refreshToken : refreshTokens) {
            assertThatThrownBy(() -> reissue(refreshToken)).satisfies(this::assertUnauthenticated);
        }
    }

    private void assertUnauthenticated(Throwable thrown) {
        assertThat(thrown).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
        );
    }

}
