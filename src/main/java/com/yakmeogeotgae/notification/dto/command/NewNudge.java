package com.yakmeogeotgae.notification.dto.command;

import com.yakmeogeotgae.notification.domain.NudgePhrase;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewNudge(
    List<Long> receiverIds,
    NudgePhrase phrase
) {

    public static NewNudge of(List<Long> receiverIds, NudgePhrase phrase) {
        return NewNudge.builder()
            .receiverIds(receiverIds.stream().distinct().toList())
            .phrase(phrase)
            .build();
    }

}
