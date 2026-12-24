package com.yakmeogeotgae.notification;

import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.dto.result.PushResult;
import com.yakmeogeotgae.notification.implement.PushClient;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * {@link FakePushClientContextCustomizerFactory}가 실제 클라이언트를 이 fake로 바꾸고,
 * {@link FakePushClientResetListener}가 테스트마다 비운다.
 */
public final class FakePushClient implements PushClient {

    private final List<Push> pushes = new CopyOnWriteArrayList<>();
    private final Set<String> unusableTokens = ConcurrentHashMap.newKeySet();
    private final Set<String> rejectedTokens = ConcurrentHashMap.newKeySet();
    private final Set<String> failingTokens = ConcurrentHashMap.newKeySet();
    private volatile CountDownLatch response = new CountDownLatch(0);
    private volatile boolean failing;

    /** FCM이 더는 쓸 수 없다고 답하게 한다. */
    public void expire(String fcmToken) {
        unusableTokens.add(fcmToken);
    }

    /** FCM이 등록 해제가 아닌 오류로 답하게 한다. */
    public void reject(String fcmToken) {
        rejectedTokens.add(fcmToken);
    }

    public void fail() {
        this.failing = true;
    }

    /** 이 기기가 있는 발송만 실패하게 한다. */
    public void failTo(String fcmToken) {
        failingTokens.add(fcmToken);
    }

    /** {@link #respond()}를 부를 때까지 답하지 않는다. */
    public void hang() {
        this.response = new CountDownLatch(1);
    }

    public void respond() {
        response.countDown();
    }

    /** 답한 발송만 있다. */
    public List<Push> pushes() {
        return List.copyOf(pushes);
    }

    void reset() {
        respond();
        pushes.clear();
        unusableTokens.clear();
        rejectedTokens.clear();
        failingTokens.clear();
        failing = false;
    }

    @Override
    public PushResult send(Notification notification, List<String> fcmTokens) {
        awaitResponse();
        if (failing || fcmTokens.stream().anyMatch(failingTokens::contains)) {
            throw new IllegalStateException("FCM을 쓸 수 없다");
        }
        pushes.add(new Push(notification, List.copyOf(fcmTokens)));

        List<String> expiredTokens = fcmTokens.stream()
            .filter(unusableTokens::contains)
            .toList();

        long rejectedCount = fcmTokens.stream()
            .filter(rejectedTokens::contains)
            .count();

        return PushResult.of(fcmTokens.size() - expiredTokens.size() - (int) rejectedCount, expiredTokens);
    }

    /** 부른 쪽이 기다려도 테스트가 멈추지 않게 10초 뒤에는 답한다. */
    private void awaitResponse() {
        try {
            response.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record Push(
        Notification notification,
        List<String> fcmTokens
    ) {

    }

}
