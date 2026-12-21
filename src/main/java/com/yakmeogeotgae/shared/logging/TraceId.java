package com.yakmeogeotgae.shared.logging;

import java.util.UUID;

final class TraceId {

    private TraceId() {
    }

    /** 로그 한 줄이 길어지지 않게 UUID의 앞 16자만 쓴다. */
    static String generate() {
        return UUID.randomUUID()
            .toString()
            .replace("-", "")
            .substring(0, 16);
    }

}
