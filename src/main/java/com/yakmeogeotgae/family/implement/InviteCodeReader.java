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
    private final FamilyValidator familyValidator;

    public Optional<InviteCode> findUsable(Long familyId, Long memberId) {
        familyValidator.validateLeader(familyId, memberId);

        return onlyUsable(
            inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
        );
    }

    public Optional<InviteCode> findUsableByCode(String code) {
        return onlyUsable(
            inviteCodeRepository.findByCodeAndStatus(InviteCode.normalize(code), EntityStatus.ACTIVE)
        );
    }

    public Optional<InviteCode> findUsableByFamily(Long familyId, String code) {
        return onlyUsable(
            inviteCodeRepository
                .findByFamilyIdAndCodeAndStatus(familyId, InviteCode.normalize(code), EntityStatus.ACTIVE)
        );
    }

    private Optional<InviteCode> onlyUsable(Optional<InviteCode> found) {
        LocalDateTime now = LocalDateTime.now();

        return found.filter(inviteCode -> inviteCode.isUsable(now));
    }

}
