package com.yakmeogeotgae.member.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Member extends BaseEntity {

    @Embedded
    private Nickname nickname;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ProfileIcon profileIcon;

    /** 가입 동의를 마쳐야 회원이 된다(R-MEMBER-1). 동의는 만들어질 때 이미 확인됐다. */
    public static Member signUp(Nickname nickname, ProfileIcon profileIcon, SignUpConsent consent) {
        requireNonNull(consent, "consent");

        Member member = new Member();

        member.nickname = requireNonNull(nickname, "nickname");
        member.profileIcon = requireNonNull(profileIcon, "profileIcon");

        return member;
    }

    public void changeNickname(Nickname nickname) {
        this.nickname = requireNonNull(nickname, "nickname");
    }

    public void changeProfileIcon(ProfileIcon profileIcon) {
        this.profileIcon = requireNonNull(profileIcon, "profileIcon");
    }

    /** 닉네임과 프로필 아이콘을 남기지 않는다. 행은 남아 이 회원이 남긴 기록이 가리킨다(R-MEMBER-4). */
    public void withdraw(LocalDateTime now) {
        delete(now);
        this.nickname = null;
        this.profileIcon = null;
    }

}
