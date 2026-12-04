package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    boolean existsByProviderAndProviderMemberId(SocialProvider provider, String providerMemberId);

    Optional<SocialAccount> findByProviderAndProviderMemberId(SocialProvider provider, String providerMemberId);

    void deleteByMemberId(Long memberId);

}
