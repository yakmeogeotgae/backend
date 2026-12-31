package com.yakmeogeotgae.auth;

import java.util.List;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/** 저장소에 키를 두지 않으려고 실행할 때 만든 키를 넣는다. {@code META-INF/spring.factories}에 등록한다. */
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
