package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SocialAccountManager {

    private final SocialAccountRepository socialAccountRepository;

    /** 가입한 소셜 계정의 회원 식별자를 찾는다. 가입하지 않았으면 거절한다. */
    public Long findMemberId(SocialIdentity identity) {
        return socialAccountRepository.findByProviderAndProviderMemberId(
            identity.provider(),
            identity.providerMemberId()
        )
            .map(SocialAccount::getMemberId)
            .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_SIGNED_UP));
    }

    /** 이미 가입한 소셜 계정이면 거절한다. */
    public void rejectSignedUp(SocialIdentity identity) {
        if (socialAccountRepository.existsByProviderAndProviderMemberId(
            identity.provider(),
            identity.providerMemberId()
        )) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
        }
    }

    /** 같은 소셜 계정의 가입이 동시에 오면 DB의 유일 제약이 하나만 통과시킨다(R-AUTH-1). 진 쪽은 이미 가입한 것으로 거절한다. */
    public SocialAccount append(Long memberId, SocialIdentity identity) {
        try {
            return socialAccountRepository.saveAndFlush(
                SocialAccount.of(memberId, identity.provider(), identity.providerMemberId())
            );
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
        }
    }

}
