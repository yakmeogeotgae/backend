package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyDeleted;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 삭제한 가족에 딸린 행을 지운다. 삭제 상태로 바꾸는 일은 {@link FamilyManager}가 맡는다. */
@Component
@RequiredArgsConstructor
public class FamilyEraser {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteCodeManager inviteCodeManager;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 확인하지 않은 내보내짐 안내가 있으면 그 구성원과 가족의 행은 남긴다. 삭제하지 않은 가족이면 아무것도 하지 않는다.
     *
     * <p>
     * 가족의 행을 삭제 상태와 관계없이 잠근다. 마지막 안내 둘의 확인이나 가족 삭제와 안내의 확인이 겹쳐도, 뒤의 요청이 앞의 결과를 보고 남은 행을 지운다.
     */
    @Transactional
    public void erase(Long familyId) {
        familyRepository.findForUpdateById(familyId)
            .filter(Family::isDeleted)
            .ifPresent(this::eraseWithoutNotice);
    }

    /** 가족 삭제와 겹친 등록이 뒤늦게 저장한 행이 있을 수 있어, 안내가 없어질 때도 딸린 행을 모두 지운다. */
    private void eraseWithoutNotice(Family family) {
        Long familyId = family.getId();

        eventPublisher.publishEvent(new FamilyDeleted(familyId));
        inviteCodeManager.delete(familyId);
        familyMemberRepository.deleteAllByFamilyIdAndRemovalNoticePending(familyId, false);

        if (!familyMemberRepository.existsByFamilyId(familyId)) {
            familyRepository.delete(family);
        }
    }

}
