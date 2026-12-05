package com.yakmeogeotgae.member.application.dto;

import java.util.Map;
import lombok.AccessLevel;
import lombok.Builder;

/** 탈퇴하는 가족장이 가족마다 고른 다음 가족장. 가족 ID별 다음 가족장의 회원 ID다. 고른 것이 없으면 비어 있다. */
@Builder(access = AccessLevel.PRIVATE)
public record ChooseNextLeaders(
    Map<Long, Long> nextLeaderIds
) {

    public static ChooseNextLeaders from(Map<Long, Long> nextLeaderIds) {
        return ChooseNextLeaders.builder()
            .nextLeaderIds(nextLeaderIds)
            .build();
    }

}
