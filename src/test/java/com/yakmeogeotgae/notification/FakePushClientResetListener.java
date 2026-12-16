package com.yakmeogeotgae.notification;

import com.yakmeogeotgae.shared.AsyncTasks;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

/** 컨텍스트를 함께 쓰는 테스트끼리 보낸 알림이 섞이지 않게 한다. */
class FakePushClientResetListener implements TestExecutionListener {

    @Override
    public void beforeTestMethod(TestContext testContext) {
        if (testContext.hasApplicationContext()) {
            testContext.getApplicationContext()
                .getBeanProvider(FakePushClient.class)
                .ifAvailable(FakePushClient::reset);
        }
    }

    /** 다른 스레드가 알림을 보내는 동안 다음 테스트가 DB를 비우지 않게 한다. */
    @Override
    public void afterTestMethod(TestContext testContext) {
        if (testContext.hasApplicationContext()) {
            var context = testContext.getApplicationContext();
            context.getBeanProvider(FakePushClient.class).ifAvailable(FakePushClient::respond);
            context.getBeanProvider(AsyncTasks.class).ifAvailable(AsyncTasks::awaitAll);
        }
    }

}
