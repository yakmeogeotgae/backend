package com.yakmeogeotgae.auth;

import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

/** 테스트마다 {@link FakeSocialTokenClients}를 비운다. 컨텍스트를 함께 쓰는 테스트끼리 확인할 토큰과 받은 토큰이 섞이지 않게 한다. */
class FakeSocialTokenClientsResetListener implements TestExecutionListener {

    @Override
    public void beforeTestMethod(TestContext testContext) {
        if (testContext.hasApplicationContext()) {
            testContext.getApplicationContext()
                .getBeanProvider(FakeSocialTokenClients.class)
                .ifAvailable(FakeSocialTokenClients::reset);
        }
    }

}
