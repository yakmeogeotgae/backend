package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.auth.implement.AccessTokenVerifier;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.presentation.security.SecurityConfig;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * 표현 계층 테스트에 운영과 같은 보안 설정을 붙인다. 토큰의 확인은 목이 아니라 실제 구현이 하므로, 인증이 필요한 요청은 {@link TokenIssuer}로 발급한 토큰을
 * 보낸다.
 */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
@Import({SecurityConfig.class, AccessTokenVerifier.class, TokenIssuer.class})
public class ControllerSliceSecurity {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

}
