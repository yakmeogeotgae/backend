package com.yakmeogeotgae.auth.implement;

/** Apple이 확인해 준 ID 토큰의 계정과, 그 토큰을 받은 앱의 ID. 인가 코드는 같은 앱 ID로만 Apple 토큰으로 바꿀 수 있다. */
public record AppleIdentity(
    String appleMemberId,
    String clientId
) {

    /** 이 계정이 소셜 계정의 Apple 계정과 같은지 답한다. */
    public boolean isOf(SocialIdentity socialIdentity) {
        return socialIdentity.isAppleAccount() && appleMemberId.equals(socialIdentity.providerMemberId());
    }

}
