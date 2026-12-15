package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SocialAccountReader {

    private final SocialAccountRepository socialAccountRepository;

    public Long findMemberId(SocialIdentity identity) {
        return socialAccountRepository.findByProviderAndProviderMemberIdAndStatus(
            identity.provider(),
            identity.providerMemberId(),
            EntityStatus.ACTIVE
        )
            .map(SocialAccount::getMemberId)
            .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_SIGNED_UP));
    }

}
