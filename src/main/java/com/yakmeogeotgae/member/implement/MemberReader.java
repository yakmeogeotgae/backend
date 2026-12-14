package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberReader {

    private final MemberRepository memberRepository;

    /** 토큰이 유효해도 탈퇴한 회원일 수 있다. */
    public Member find(Long memberId) {
        return memberRepository.findByIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public List<Member> findAll(Collection<Long> memberIds) {
        return memberRepository.findAllByIdInAndStatus(memberIds, EntityStatus.ACTIVE);
    }

    /** 회원이 남긴 기록은 탈퇴한 뒤에도 남아 탈퇴한 회원도 찾는다. */
    public List<Member> findForRecords(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds);
    }

    /** 같은 회원을 바꾸는 요청이 겹치면 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. 트랜잭션 안에서 부른다. */
    public Member findForChange(Long memberId) {
        return memberRepository.findForUpdateByIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

}
