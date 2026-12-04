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

    /** 회원이 없거나 삭제됐으면 리소스를 찾을 수 없다고 거절한다. 토큰이 유효해도 탈퇴한 회원일 수 있다(ADR-0009). */
    public Member find(Long memberId) {
        return memberRepository.findByIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 받은 ID의 회원을 찾는다. 없거나 탈퇴한 회원은 결과에서 빠진다. */
    public List<Member> findAll(Collection<Long> memberIds) {
        return memberRepository.findAllByIdInAndStatus(memberIds, EntityStatus.ACTIVE);
    }

    /**
     * 바꿀 회원을 찾는다. 거절은 {@link #find}와 같다. 회원의 행을 쓰기 잠금으로 읽어, 같은 회원을 바꾸는 요청이 겹치면 뒤의 요청은 앞의 요청이 저장한 결과를 본다.
     * 트랜잭션 안에서 부른다.
     */
    public Member findForChange(Long memberId) {
        return memberRepository.findForUpdateByIdAndStatus(memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

}
