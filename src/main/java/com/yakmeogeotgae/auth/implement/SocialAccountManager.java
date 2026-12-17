package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SocialAccountManager {

    private final SocialAccountRepository socialAccountRepository;

    public void rejectSignedUp(SocialIdentity identity) {
        if (socialAccountRepository.existsByProviderAndProviderMemberId(
            identity.provider(),
            identity.providerMemberId()
        )) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
        }
    }

    /** 같은 소셜 계정의 가입이 동시에 오면 DB의 유일 제약이 하나만 통과시킨다. 진 쪽은 이미 가입한 것으로 거절한다. */
    public SocialAccount append(Long memberId, SocialIdentity identity) {
        try {
            return socialAccountRepository.saveAndFlush(
                SocialAccount.link(memberId, identity.provider(), identity.providerMemberId())
            );
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
        }
    }

    /** 삭제 상태로 남기면 로그인 연결 정보가 남고 같은 계정이 다시 가입하지 못해, 행까지 지운다. 탈퇴하지 않은 회원은 소셜 계정을 하나 가진다. */
    @Transactional
    public SocialIdentity unlink(Long memberId) {
        SocialAccount socialAccount = socialAccountRepository.findByMemberId(memberId).orElseThrow();
        socialAccountRepository.delete(socialAccount);

        return SocialIdentity.of(socialAccount.getProvider(), socialAccount.getProviderMemberId());
    }

}
