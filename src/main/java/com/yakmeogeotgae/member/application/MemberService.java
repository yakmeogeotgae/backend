package com.yakmeogeotgae.member.application;

import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberManager;
import com.yakmeogeotgae.member.implement.MemberReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberReader memberReader;
    private final MemberManager memberManager;

    public Member findMember(Long memberId) {
        return memberReader.find(memberId);
    }

    public Member updateMember(Long memberId, UpdateMemberProfile profile) {
        return memberManager.update(memberId, profile.nickname(), profile.profileIcon());
    }

}
