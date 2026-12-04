package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import java.util.List;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * 모든 Spring 테스트에서 실제 소셜 로그인 클라이언트와 Apple 토큰 해지의 클라이언트를 {@link FakeSocialTokenClients}로 바꾼다.
 * {@code META-INF/spring.factories}에 등록한다.
 *
 * <p>
 * 모든 테스트가 같은 방법으로 바꿔서 설정이 같은 테스트끼리 컨텍스트를 다시 쓴다. 테스트 클래스마다 대역이나 설정을 따로 넣으면 컨텍스트가 클래스마다 생기고, 컨텍스트마다 DB 연결을
 * 붙잡아 PostgreSQL의 연결 한도를 넘는다.
 */
class FakeSocialTokenClientsContextCustomizerFactory implements ContextCustomizerFactory {

    @Override
    public ContextCustomizer createContextCustomizer(
        Class<?> testClass,
        List<ContextConfigurationAttributes> configAttributes
    ) {
        return new FakeSocialTokenClientsCustomizer();
    }

    /** record의 equals가 모든 테스트의 이 설정을 같게 본다. */
    private record FakeSocialTokenClientsCustomizer() implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            context.addBeanFactoryPostProcessor(FakeSocialTokenClientsCustomizer::replaceClients);
        }

        /** 실제 클라이언트가 없는 컨텍스트(컨트롤러 슬라이스 등)는 그대로 둔다. */
        private static void replaceClients(ConfigurableListableBeanFactory beanFactory) {
            String[] realClients = beanFactory.getBeanNamesForType(SocialTokenClient.class, true, false);
            if (realClients.length == 0) {
                return;
            }
            BeanDefinitionRegistry registry = (BeanDefinitionRegistry) beanFactory;
            for (String name : realClients) {
                registry.removeBeanDefinition(name);
            }
            FakeSocialTokenClients fakes = new FakeSocialTokenClients();
            beanFactory.registerSingleton("fakeSocialTokenClients", fakes);
            beanFactory.registerSingleton("fakeKakaoTokenClient", fakes.kakao());
            beanFactory.registerSingleton("fakeAppleTokenClient", fakes.apple());
            // 실제 Apple 클라이언트는 Apple 토큰 해지의 클라이언트이기도 해서, 지우면 그 빈도 사라진다.
            beanFactory.registerSingleton("fakeAppleAuthorizationClient", fakes.appleAuthorization());
        }

    }

}
