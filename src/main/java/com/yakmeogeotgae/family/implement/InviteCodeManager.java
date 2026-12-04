package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class InviteCodeManager {

    private final InviteCodeRepository inviteCodeRepository;
    private final InviteCodeGenerator inviteCodeGenerator;

    /** 가족의 초대 코드를 새 코드로 발급한다. 초대 코드가 이미 있으면 다시 발급해 이전 코드를 남기지 않는다(R-FAMILY-4). */
    @Transactional
    public InviteCode issue(Long familyId) {
        String code = inviteCodeGenerator.generate();
        LocalDateTime now = LocalDateTime.now();

        return inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .map(inviteCode -> {
                inviteCode.reissue(code, now);

                return inviteCode;
            })
            .orElseGet(() -> inviteCodeRepository.save(InviteCode.issue(familyId, code, now)));
    }

    /** 가족의 초대 코드 행을 지운다. 초대 코드가 없으면 아무것도 하지 않는다. */
    public void delete(Long familyId) {
        inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .ifPresent(inviteCodeRepository::delete);
    }

}
