package com.yakmeogeotgae.notification.dto.result;

import com.yakmeogeotgae.member.domain.Member;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record ReceiverToNudge(
    @Schema(description = "받을 구성원의 회원 id. 잔소리를 보낼 때 `receiverIds`에 넣는다", example = "5")
    Long memberId,

    @Schema(description = "닉네임", example = "아빠")
    String nickname,

    @Schema(description = "프로필 아이콘 코드", example = "ICON_3")
    String profileIcon,

    @Schema(description = "다시 보낼 수 있는 시각. 대기 중일 때만 있고, 없으면 지금 보낼 수 있다", example = "2026-12-17T08:15:00")
    LocalDateTime availableAt
) {

    /** 대기 중이 아니면 {@code availableAt}에 {@code null}을 넘긴다. */
    public static ReceiverToNudge of(Member member, LocalDateTime availableAt) {
        return ReceiverToNudge.builder()
            .memberId(member.getId())
            .nickname(member.getNickname().value())
            .profileIcon(member.getProfileIcon().name())
            .availableAt(availableAt)
            .build();
    }

}
