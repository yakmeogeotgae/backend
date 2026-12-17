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
    private final FamilyValidator familyValidator;

    @Transactional
    public InviteCode issue(Long familyId, Long memberId) {
        familyValidator.validateLeader(familyId, memberId);

        String code = inviteCodeGenerator.generate();
        LocalDateTime now = LocalDateTime.now();

        return inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .map(inviteCode -> {
                inviteCode.reissue(code, now);

                return inviteCode;
            })
            .orElseGet(() -> inviteCodeRepository.save(InviteCode.issue(familyId, code, now)));
    }

    public void delete(Long familyId) {
        inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .ifPresent(inviteCodeRepository::delete);
    }

}
