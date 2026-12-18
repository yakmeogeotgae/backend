package com.yakmeogeotgae.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@IntegrationTest
@RequiredArgsConstructor
class ApiPathTest {

    private final RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void 앱_API의_경로는_모두_api와_버전으로_시작한다() {
        var paths = requestMappingHandlerMapping.getHandlerMethods()
            .entrySet()
            .stream()
            .filter(entry -> entry.getValue().getBeanType().getPackageName().startsWith("com.yakmeogeotgae"))
            .flatMap(entry -> entry.getKey().getPatternValues().stream());

        assertThat(paths).isNotEmpty().allMatch(path -> path.matches("/api/v\\d+/.*"));
    }

}
