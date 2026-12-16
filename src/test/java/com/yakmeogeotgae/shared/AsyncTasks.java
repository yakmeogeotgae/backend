package com.yakmeogeotgae.shared;

import java.util.concurrent.Phaser;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 다른 스레드에 맡긴 일을 맡긴 때부터 세어, 모두 끝날 때까지 기다리게 한다. */
public final class AsyncTasks {

    private final Phaser running = new Phaser(1);

    public Runnable decorate(Runnable task) {
        running.register();

        return () -> {
            try {
                task.run();
            } finally {
                running.arriveAndDeregister();
            }
        };
    }

    /** 실행기가 버린 일은 끝나지 않으므로 기다릴 일에서 뺀다. */
    public void forgetDiscarded() {
        running.arriveAndDeregister();
    }

    public void awaitAll() {
        int phase = running.arrive();
        try {
            running.awaitAdvanceInterruptibly(phase, 30, TimeUnit.SECONDS);
        } catch (InterruptedException | TimeoutException e) {
            throw new IllegalStateException("다른 스레드에 맡긴 일이 끝나지 않았다", e);
        }
    }

}
