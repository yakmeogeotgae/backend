package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    boolean existsByProviderAndSocialId(SocialProvider provider, String socialId);

    Optional<SocialAccount> findByProviderAndSocialIdAndStatus(
        SocialProvider provider,
        String socialId,
        EntityStatus status
    );

    Optional<SocialAccount> findByMemberId(Long memberId);

}
