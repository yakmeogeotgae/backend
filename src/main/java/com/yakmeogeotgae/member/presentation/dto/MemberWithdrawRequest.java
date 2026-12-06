package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.application.dto.ChooseNextLeaders;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 탈퇴의 본문. Apple의 두 값은 Apple 로그인을 한 번 더 해서 받는다. 다음 가족장은 다른 구성원이 있는 가족의 가족장이 담는다. 담을 값이 없으면 본문을 보내지 않는다. */
public record MemberWithdrawRequest(
    @Schema(description = "Apple 로그인이 준 인가 코드. 5분 안에 한 번만 쓸 수 있다", example = "c1a2b3...apple-code")
    String authorizationCode,

    @Schema(description = "같은 Apple 로그인이 준 ID 토큰", example = "eyJraWQi...apple-id-token")
    String identityToken,

    @Schema(description = "다른 구성원이 있는 가족의 가족장이 그런 가족마다 고른 다음 가족장. 같은 가족을 두 번 담으면 먼저 담은 것을 쓴다", example = "[{\"familyId\": \"1\", \"memberId\": \"5\"}]")
    List<@NotNull(message = "nextLeaders의 항목은 비울 수 없습니다.") @Valid NextLeader> nextLeaders
) {

    public record NextLeader(
        @NotNull(message = "familyId는 필수입니다.")
        @Schema(description = "가족의 ID", type = "string", example = "1")
        Long familyId,

        @NotNull(message = "memberId는 필수입니다.")
        @Schema(description = "다음 가족장이 될 구성원의 회원 ID", type = "string", example = "5")
        Long memberId
    ) {
    }

    /** 본문을 보내지 않은 탈퇴. */
    public static MemberWithdrawRequest empty() {
        return new MemberWithdrawRequest(null, null, null);
    }

    public RevokeAppleToken toRevokeAppleToken() {
        return RevokeAppleToken.of(authorizationCode, identityToken);
    }

    public ChooseNextLeaders toChooseNextLeaders() {
        if (nextLeaders == null) {
            return ChooseNextLeaders.from(Map.of());
        }

        return ChooseNextLeaders.from(
            nextLeaders.stream()
                .collect(Collectors.toMap(NextLeader::familyId, NextLeader::memberId, (first, second) -> first))
        );
    }

}
