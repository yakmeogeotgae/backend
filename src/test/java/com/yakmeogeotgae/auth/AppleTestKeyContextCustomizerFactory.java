package com.yakmeogeotgae.auth;

import java.util.List;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * 모든 Spring 테스트의 {@code apple.private-key}에 실행할 때 만든 키를 넣는다. 저장소에는 키를 두지 않는다.
 *
 * <p>
 * 키는 {@link FakeAppleServer#CLIENT_SECRET_KEY}다. {@code META-INF/spring.factories}에 등록한다.
 */
class AppleTestKeyContextCustomizerFactory implements ContextCustomizerFactory {

    @Override
    public ContextCustomizer createContextCustomizer(
        Class<?> testClass,
        List<ContextConfigurationAttributes> configAttributes
    ) {
        return new AppleTestKeyCustomizer();
    }

    /** record의 equals가 모든 테스트의 이 설정을 같게 본다. 키는 실행 하나에서 같아서 컨텍스트를 다시 쓴다. */
    private record AppleTestKeyCustomizer() implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            TestPropertyValues.of("apple.private-key=" + FakeAppleServer.CLIENT_SECRET_KEY).applyTo(context);
        }

    }

}
