package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.implement.InviteCodeReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FamilyService {

    private final FamilyReader familyReader;
    private final FamilyManager familyManager;
    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeManager inviteCodeManager;

    public Family createFamily(Long memberId, NewFamily newFamily) {
        Family family = familyManager.create(memberId, newFamily.name());

        log.info("[FamilyService] 가족 만들기 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public List<Family> findFamilies(Long memberId) {
        return familyReader.findJoinedBy(memberId);
    }

    public InviteCode issueInviteCode(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        InviteCode inviteCode = inviteCodeManager.issue(family.getId());

        log.info("[FamilyService] 초대 코드 발급 - familyId={}, memberId={}", family.getId(), memberId);

        return inviteCode;
    }

    /** 쓸 수 있는 초대 코드는 많아야 하나다(R-FAMILY-4). */
    public List<InviteCode> findInviteCodes(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        return inviteCodeReader.findUsable(family.getId())
            .stream()
            .toList();
    }

}
