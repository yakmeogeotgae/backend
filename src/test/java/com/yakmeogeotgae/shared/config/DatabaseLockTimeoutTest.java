package com.yakmeogeotgae.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.family.dto.request.FamilyRenameRequest;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.E2ERequests;
import com.yakmeogeotgae.shared.E2ETest;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.json.JsonContent;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@E2ETest
class DatabaseLockTimeoutTest {

    private final E2ERequests requests;
    private final TokenIssuer tokenIssuer;
    private final FamilyManager familyManager;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final TransactionTemplate transactionTemplate;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    DatabaseLockTimeoutTest(
        @LocalServerPort int port,
        ObjectMapper objectMapper,
        TokenIssuer tokenIssuer,
        FamilyManager familyManager,
        FamilyRepository familyRepository,
        MemberRepository memberRepository,
        TransactionTemplate transactionTemplate
    ) {
        this.requests = new E2ERequests(port, objectMapper);
        this.tokenIssuer = tokenIssuer;
        this.familyManager = familyManager;
        this.familyRepository = familyRepository;
        this.memberRepository = memberRepository;
        this.transactionTemplate = transactionTemplate;
    }

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    /** 상한이 없으면 요청은 이 트랜잭션이 끝날 때까지 기다린다. 10초만 기다려 트랜잭션을 끝낸다. */
    @Test
    void 다른_작업이_놓지_않는_잠금을_기다리는_요청은_잠시_후_다시_시도하라고_거절되고_저장되지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var accessToken = tokenIssuer.issueAccessToken(leaderId, LocalDateTime.now());
        var body = requests.json(new FamilyRenameRequest("본가"));

        var response = transactionTemplate.execute(status -> {
            familyRepository.findForUpdateById(familyId);
            var rename = executor.submit(
                () -> requests.send(HttpMethod.PATCH, "/api/v1/families/" + familyId, accessToken, body, 503)
            );

            return assertDoesNotThrow(() -> rename.get(10, TimeUnit.SECONDS));
        });

        assertThat(new JsonContent(response)).extractingPath("$.error.code")
            .isEqualTo("DEFAULT_TEMPORARILY_UNAVAILABLE");
        assertThat(familyRepository.findById(familyId)).map(Family::getName)
            .contains(new FamilyName("우리 가족"));
    }

}
