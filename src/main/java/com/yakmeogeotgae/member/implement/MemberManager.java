package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.member.input.NewMemberProfile;
import com.yakmeogeotgae.member.input.NewSignUpConsent;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberManager {

    private final MemberRepository memberRepository;
    private final MemberReader memberReader;
    private final Clock clock;

    /** 값의 규칙을 확인해 저장하지 않은 회원을 만든다. 소셜 서버를 부르기 전에 거절하려고 저장과 나눴다. */
    public Member newMember(NewMemberProfile profile, NewSignUpConsent consent) {
        return Member.signUp(
            new Nickname(profile.nickname()),
            profile.profileIcon(),
            new SignUpConsent(consent.termsAgreed(), consent.privacyAgreed(), consent.ageConfirmed())
        );
    }

    public Member append(Member member) {
        return memberRepository.save(member);
    }

    /** 닉네임을 만든 다음에 바꿔서, 닉네임이 규칙에 어긋나면 아무것도 바뀌지 않는다. 아이콘은 요청에서 enum으로 받는다. */
    @Transactional
    public Member update(Long memberId, String nickname, ProfileIcon profileIcon) {
        Member member = memberReader.findForChange(memberId);
        Nickname newNickname = new Nickname(nickname);

        member.changeNickname(newNickname);
        member.changeProfileIcon(profileIcon);

        return member;
    }

    /** 회원을 탈퇴시킨다. 없거나 이미 탈퇴한 회원이면 거절한다. */
    @Transactional
    public void withdraw(Long memberId) {
        Member member = memberReader.findForChange(memberId);

        member.withdraw(LocalDateTime.now(clock));
    }

}
