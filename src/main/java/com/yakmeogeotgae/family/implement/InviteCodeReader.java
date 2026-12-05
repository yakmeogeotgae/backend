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

    /** 가족의 쓸 수 있는 초대 코드를 찾는다. 만든 적이 없거나 만료됐으면 없다(R-FAMILY-5). */
    public Optional<InviteCode> findUsable(Long familyId) {
        return onlyUsable(inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE));
    }

    /** 입력한 코드의 쓸 수 있는 초대 코드를 찾는다. 그런 코드가 없거나 만료됐으면 없다. */
    public Optional<InviteCode> findUsableByCode(String code) {
        return onlyUsable(
            inviteCodeRepository.findByCodeAndStatus(InviteCode.normalize(code), EntityStatus.ACTIVE)
        );
    }

    /** 가족에 참여할 때 쓰는 초대 코드를 찾는다. 입력한 코드가 그 가족의 쓸 수 있는 코드가 아니면 없다. */
    public Optional<InviteCode> findForJoin(Long familyId, String code) {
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
