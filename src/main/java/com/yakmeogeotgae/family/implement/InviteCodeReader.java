package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InviteCodeReader {

    private final InviteCodeRepository inviteCodeRepository;

    public Optional<InviteCode> findUsable(Long familyId) {
        Optional<InviteCode> inviteCode = onlyUsable(
            inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
        );

        return inviteCode;
    }

    public Optional<InviteCode> findUsableByCode(String code) {
        Optional<InviteCode> inviteCode = onlyUsable(
            inviteCodeRepository.findByCodeAndStatus(InviteCode.normalize(code), EntityStatus.ACTIVE)
        );

        return inviteCode;
    }

    public Optional<InviteCode> findForJoin(Long familyId, String code) {
        Optional<InviteCode> inviteCode = onlyUsable(
            inviteCodeRepository
                .findByFamilyIdAndCodeAndStatus(familyId, InviteCode.normalize(code), EntityStatus.ACTIVE)
        );

        return inviteCode;
    }

    private Optional<InviteCode> onlyUsable(Optional<InviteCode> found) {
        LocalDateTime now = LocalDateTime.now();

        return found.filter(inviteCode -> inviteCode.isUsable(now));
    }

}
