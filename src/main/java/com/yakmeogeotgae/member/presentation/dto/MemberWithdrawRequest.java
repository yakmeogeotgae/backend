package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import io.swagger.v3.oas.annotations.media.Schema;

/** Apple 회원이 탈퇴할 때 보내는 본문. 두 값은 Apple 로그인을 한 번 더 해서 받는다. 카카오 회원은 본문을 보내지 않는다. */
public record MemberWithdrawRequest(
    @Schema(description = "Apple 로그인이 준 인가 코드. 5분 안에 한 번만 쓸 수 있다", example = "c1a2b3...apple-code")
    String authorizationCode,

    @Schema(description = "같은 Apple 로그인이 준 ID 토큰", example = "eyJraWQi...apple-id-token")
    String identityToken
) {

    public RevokeAppleToken toRevokeAppleToken() {
        return RevokeAppleToken.of(authorizationCode, identityToken);
    }

}
