package com.yakmeogeotgae.auth.implement;

/** 인가 코드는 같은 앱 ID로만 Apple 토큰으로 바꿀 수 있어, 토큰을 받은 앱의 ID를 함께 둔다. */
public record AppleIdentity(
    String appleMemberId,
    String clientId
) {

    public boolean isOf(SocialIdentity socialIdentity) {
        return socialIdentity.isAppleAccount() && appleMemberId.equals(socialIdentity.providerMemberId());
    }

}
