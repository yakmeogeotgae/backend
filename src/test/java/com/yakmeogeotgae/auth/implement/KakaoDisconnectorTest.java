package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeKakaoConnectionClient;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class KakaoDisconnectorTest {

    private static final Long MEMBER_ID = 7L;
    private static final String KAKAO_MEMBER_ID = "9876543210";

    private FakeKakaoConnectionClient kakao;
    private KakaoDisconnector disconnector;

    @BeforeEach
    void setUp() {
        kakao = new FakeKakaoConnectionClient();
        disconnector = new KakaoDisconnector(kakao);
    }

    @Test
    void 카카오_회원이면_그_회원의_카카오_회원번호로_연결을_해제하고_경고를_남기지_않는다(CapturedOutput output) {
        disconnector.disconnect(MEMBER_ID, new SocialIdentity(SocialProvider.KAKAO, KAKAO_MEMBER_ID));

        assertThat(kakao.disconnections()).containsExactly(KAKAO_MEMBER_ID);
        assertThat(output.getAll()).contains("[KakaoDisconnector]", "memberId=" + MEMBER_ID)
            .doesNotContain("WARN", KAKAO_MEMBER_ID);
    }

    @Test
    void 연결을_해제하지_못해도_예외를_던지지_않고_회원_id와_함께_경고를_남긴다(CapturedOutput output) {
        kakao.fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);

        disconnector.disconnect(MEMBER_ID, new SocialIdentity(SocialProvider.KAKAO, KAKAO_MEMBER_ID));

        assertThat(output.getAll()).contains("WARN", "[KakaoDisconnector]", "memberId=" + MEMBER_ID)
            .doesNotContain(KAKAO_MEMBER_ID);
    }

    @Test
    void Apple_회원이면_카카오를_부르지_않는다() {
        disconnector.disconnect(MEMBER_ID, new SocialIdentity(SocialProvider.APPLE, "001234.apple-member.0001"));

        assertThat(kakao.disconnections()).isEmpty();
    }

}
