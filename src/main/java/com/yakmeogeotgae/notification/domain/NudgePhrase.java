package com.yakmeogeotgae.notification.domain;

import lombok.RequiredArgsConstructor;

/** 앱이 이름으로 골라 보낸다. 이름은 바꾸지 않는다. */
@RequiredArgsConstructor
public enum NudgePhrase {

    TIME_TO_GIVE("약 먹일 시간이에요"),
    TAKE_CARE("%s 약 챙겨 주세요"),
    RECORD_IF_GIVEN("먹였으면 기록해 주세요");

    private final String template;

    /** 반려동물의 이름이 없는 문구는 이름을 쓰지 않는다. */
    public String textFor(String petName) {
        return template.formatted(petName);
    }

}
