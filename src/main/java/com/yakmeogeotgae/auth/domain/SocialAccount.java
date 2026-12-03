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

/** 회원이 가입에 쓴 계정. 제공자와 제공자 회원 ID의 짝이 한 회원에게만 속한다(R-AUTH-1). */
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

    public static SocialAccount of(Long memberId, SocialProvider provider, String providerMemberId) {
        validate(memberId, providerMemberId);

        SocialAccount socialAccount = new SocialAccount();

        socialAccount.memberId = memberId;
        socialAccount.provider = requireNonNull(provider, "provider");
        socialAccount.providerMemberId = providerMemberId;

        return socialAccount;
    }

    private static void validate(Long memberId, String providerMemberId) {
        requireNonNull(memberId, "memberId");
        requireNonNull(providerMemberId, "providerMemberId");
    }

}
