package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SocialAccountValidator {

    private final SocialAccountRepository socialAccountRepository;

    public void validateNotSignedUp(SocialIdentity identity) {
        if (socialAccountRepository.existsByProviderAndSocialId(
            identity.provider(),
            identity.socialId()
        )) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
        }
    }

}
