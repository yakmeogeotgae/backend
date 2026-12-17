package com.yakmeogeotgae.auth.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"provider", "provider_member_id"}))
public class SocialAccount extends BaseEntity {

    @Column(nullable = false, unique = true)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    @Column(nullable = false, length = 255)
    private String providerMemberId;

    public static SocialAccount link(Long memberId, SocialProvider provider, String providerMemberId) {
        SocialAccount socialAccount = new SocialAccount();

        socialAccount.memberId = requireNonNull(memberId, "memberId");
        socialAccount.provider = requireNonNull(provider, "provider");
        socialAccount.providerMemberId = requireNonNull(providerMemberId, "providerMemberId");

        return socialAccount;
    }

}
