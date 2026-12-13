package com.yakmeogeotgae.member.fixture;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;

public final class MemberRows {

    private MemberRows() {
    }

    public static Member save(MemberRepository memberRepository) {
        return memberRepository.saveAndFlush(MemberFixture.member().create());
    }

    public static Member find(MemberRepository memberRepository, Long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }

}
