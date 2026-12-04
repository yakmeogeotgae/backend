package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient;
import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AppleTokenRevokerTest {

    private static final Long MEMBER_ID = 7L;
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final String ID_TOKEN = "eyJraWQiOiJhcHBsZSJ9.identity-token.signature";
    private static final SocialIdentity APPLE_MEMBER = new SocialIdentity(SocialProvider.APPLE, APPLE_MEMBER_ID);

    private FakeAppleAuthorizationClient apple;
    private AppleTokenRevoker revoker;

    @BeforeEach
    void setUp() {
        apple = new FakeAppleAuthorizationClient();
        revoker = new AppleTokenRevoker(apple);
    }

    @Covers({"68:AC-1", "68:AC-8"})
    @Test
    void Apple_회원의_ID_토큰과_인가_코드면_그_토큰을_받은_앱_ID로_해지한다(CapturedOutput output) {
        apple.confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);

        revoker.revoke(MEMBER_ID, APPLE_MEMBER, CODE, ID_TOKEN);

        assertThat(apple.revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
        assertThat(output.getAll()).doesNotContain("WARN", CODE, ID_TOKEN);
    }

    @Covers({"68:AC-3", "68:AC-8"})
    @ParameterizedTest(name = "인가 코드 [{0}], ID 토큰 [{1}]")
    @CsvSource(nullValues = "null", value = {
        "null, null",
        "null, " + ID_TOKEN,
        CODE + ", null",
        "'', " + ID_TOKEN,
        CODE + ", ''",
        "' ', " + ID_TOKEN
    })
    void Apple_회원이_해지할_값을_다_보내지_않으면_Apple을_부르지_않고_경고를_남긴다(
        String code,
        String idToken,
        CapturedOutput output
    ) {
        apple.confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);

        revoker.revoke(MEMBER_ID, APPLE_MEMBER, code, idToken);

        assertThat(apple.identifiedTokens()).isEmpty();
        assertThat(apple.revocations()).isEmpty();
        assertWarnedWithoutSecrets(output);
    }

    @Covers({"68:AC-4", "68:AC-8"})
    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"DEFAULT_UNAUTHENTICATED", "AUTH_PROVIDER_UNAVAILABLE"})
    void ID_토큰을_확인하지_못하면_해지하지_않고_경고를_남긴다(ErrorCode failure, CapturedOutput output) {
        apple.failIdentify(failure);

        revoker.revoke(MEMBER_ID, APPLE_MEMBER, CODE, ID_TOKEN);

        assertThat(apple.revocations()).isEmpty();
        assertWarnedWithoutSecrets(output);
    }

    @Covers({"68:AC-4", "68:AC-8"})
    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"DEFAULT_UNAUTHENTICATED", "AUTH_PROVIDER_UNAVAILABLE"})
    void 교환이나_해지가_실패해도_예외를_던지지_않고_경고를_남긴다(ErrorCode failure, CapturedOutput output) {
        apple.confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);
        apple.failRevoke(failure);

        revoker.revoke(MEMBER_ID, APPLE_MEMBER, CODE, ID_TOKEN);

        assertThat(apple.revocations()).hasSize(1);
        assertWarnedWithoutSecrets(output);
    }

    @Covers({"68:AC-5", "68:AC-8"})
    @Test
    void 다른_Apple_계정의_ID_토큰이면_해지하지_않고_경고를_남긴다(CapturedOutput output) {
        apple.confirm(ID_TOKEN, "001234.other-member.0002", CLIENT_ID);

        revoker.revoke(MEMBER_ID, APPLE_MEMBER, CODE, ID_TOKEN);

        assertThat(apple.revocations()).isEmpty();
        assertWarnedWithoutSecrets(output);
    }

    @Covers("68:AC-6")
    @Test
    void 카카오_회원이면_해지할_값을_보내도_Apple을_부르지_않는다() {
        apple.confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);

        revoker.revoke(MEMBER_ID, new SocialIdentity(SocialProvider.KAKAO, APPLE_MEMBER_ID), CODE, ID_TOKEN);

        assertThat(apple.identifiedTokens()).isEmpty();
        assertThat(apple.revocations()).isEmpty();
    }

    private static void assertWarnedWithoutSecrets(CapturedOutput output) {
        assertThat(output.getAll()).contains("WARN", "[AppleTokenRevoker]", "memberId=" + MEMBER_ID)
            .doesNotContain(CODE, ID_TOKEN);
    }

}
