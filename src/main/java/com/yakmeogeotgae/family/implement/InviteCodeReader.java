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
        LocalDateTime now = LocalDateTime.now();

        return inviteCodeRepository.findByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .filter(inviteCode -> inviteCode.isUsable(now));
    }

}
