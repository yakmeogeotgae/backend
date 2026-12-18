package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyReader {

    private final FamilyRepository familyRepository;

    public List<Family> findJoinedBy(Long memberId) {
        return familyRepository.findJoinedBy(memberId, EntityStatus.ACTIVE);
    }

    /** 삭제한 가족도 찾는다. */
    public List<Family> findWithRemovalNotice(Long memberId) {
        return familyRepository.findByRemovalNotice(memberId, true);
    }

    public Family find(Long familyId) {
        return familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 같은 가족에서 겹친 요청이 차례로 처리되어 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. 트랜잭션 안에서 부른다. */
    public Family findToChange(Long familyId) {
        return familyRepository.findForUpdateByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public Family findByMember(Long familyId, Long memberId) {
        return familyRepository.findByIdAndMemberId(familyId, memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 구성원이 아닌 회원에게는 가족이 있는지를 숨긴다. */
    public Family findByLeader(Long familyId, Long memberId) {
        Family family = findByMember(familyId, memberId);

        family.validateLeader(memberId);

        return family;
    }

}
