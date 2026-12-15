package com.yakmeogeotgae.member.dto.command;

import java.util.Map;
import lombok.AccessLevel;
import lombok.Builder;

/** 가족 ID별 다음 가족장의 회원 ID다. 고른 것이 없으면 비어 있다. */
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
