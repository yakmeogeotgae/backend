package com.yakmeogeotgae.notification;

import com.yakmeogeotgae.notification.implement.PushClient;
import com.yakmeogeotgae.shared.AsyncTasks;
import java.util.List;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.task.TaskDecorator;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * {@code META-INF/spring.factories}에 등록한다. 소셜 로그인의 fake처럼 모든 테스트가 같은 방법으로 클라이언트를 fake로 바꿔, 컨텍스트가 클래스마다 생기지 않는다.
 */
class FakePushClientContextCustomizerFactory implements ContextCustomizerFactory {

    @Override
    public ContextCustomizer createContextCustomizer(
        Class<?> testClass,
        List<ContextConfigurationAttributes> configAttributes
    ) {
        return new FakePushClientCustomizer();
    }

    /** record의 equals가 모든 테스트의 이 설정을 같게 본다. */
    private record FakePushClientCustomizer() implements ContextCustomizer {

        private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";

        /** 클라이언트를 바꿔도 설정은 읽는다. 저장소에 키를 두지 않으려고 실행할 때 만든 키를 넣는다. */
        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            TestPropertyValues
                .of("firebase.credentials=" + FakeFcmServer.credentials(FakeFcmServer.PRIVATE_KEY, TOKEN_URI))
                .applyTo(context);
            context.addBeanFactoryPostProcessor(FakePushClientCustomizer::replaceClient);
        }

        /** 실제 클라이언트가 없는 컨텍스트(컨트롤러 슬라이스 등)는 그대로 둔다. */
        private static void replaceClient(ConfigurableListableBeanFactory beanFactory) {
            String[] realClients = beanFactory.getBeanNamesForType(PushClient.class, true, false);
            if (realClients.length == 0) {
                return;
            }
            BeanDefinitionRegistry registry = (BeanDefinitionRegistry) beanFactory;
            for (String name : realClients) {
                registry.removeBeanDefinition(name);
            }
            beanFactory.registerSingleton("fakePushClient", new FakePushClient());
            AsyncTasks asyncTasks = new AsyncTasks();
            beanFactory.registerSingleton("asyncTasks", asyncTasks);
            beanFactory.addBeanPostProcessor(countTasks(asyncTasks));
        }

        /** 실행기가 쓰는 데코레이터를 감싸, 실행기에 맡긴 일을 모두 센다. */
        private static BeanPostProcessor countTasks(AsyncTasks asyncTasks) {
            return new BeanPostProcessor() {

                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    if (bean instanceof TaskDecorator decorator) {
                        return (TaskDecorator) task -> asyncTasks.decorate(decorator.decorate(task));
                    }

                    return bean;
                }

            };
        }

    }

}
