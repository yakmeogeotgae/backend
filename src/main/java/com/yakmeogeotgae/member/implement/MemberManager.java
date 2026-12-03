package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberManager {

    private final MemberRepository memberRepository;
    private final MemberReader memberReader;

    /** 값의 규칙을 확인해 저장하지 않은 회원을 만든다. 소셜 서버를 부르기 전에 거절하려고 저장과 나눴다. */
    public Member newMember(
        String nickname,
        String profileIcon,
        boolean termsAgreed,
        boolean privacyAgreed,
        boolean ageConfirmed
    ) {
        return Member.signUp(
            new Nickname(nickname),
            ProfileIcon.from(profileIcon),
            new SignUpConsent(termsAgreed, privacyAgreed, ageConfirmed)
        );
    }

    public Member append(Member member) {
        return memberRepository.save(member);
    }

    /** 값 객체를 모두 만든 다음에 바꿔서, 하나라도 규칙에 어긋나면 아무것도 바뀌지 않는다. */
    @Transactional
    public Member update(Long memberId, String nickname, String profileIcon) {
        Member member = memberReader.find(memberId);
        Nickname newNickname = new Nickname(nickname);
        ProfileIcon newProfileIcon = ProfileIcon.from(profileIcon);

        member.changeNickname(newNickname);
        member.changeProfileIcon(newProfileIcon);

        return member;
    }

}
