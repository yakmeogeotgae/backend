package com.yakmeogeotgae.notification.dto.result;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.notification.domain.Nudge;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

/** 대기 중인 구성원이 있다는 오류 응답의 {@code error.data}로 나간다. */
@Builder(access = AccessLevel.PRIVATE)
public record WaitingReceiver(
    @Schema(description = "대기 중인 구성원의 회원 id", example = "5")
    Long memberId,

    @Schema(description = "대기 중인 구성원의 지금 닉네임", example = "아빠")
    String nickname,

    @Schema(description = "다시 보낼 수 있는 시각", example = "2026-12-17T08:15:00")
    LocalDateTime availableAt
) {

    /** 회원이 마지막으로 받은 잔소리를 넘긴다. */
    public static WaitingReceiver of(Member member, Nudge nudge) {
        return WaitingReceiver.builder()
            .memberId(member.getId())
            .nickname(member.getNickname().value())
            .availableAt(nudge.availableAt())
            .build();
    }

}
