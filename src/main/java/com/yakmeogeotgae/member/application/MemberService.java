package com.yakmeogeotgae.member.application;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberReader memberReader;

    public Member findMember(Long memberId) {
        return memberReader.find(memberId);
    }

}
