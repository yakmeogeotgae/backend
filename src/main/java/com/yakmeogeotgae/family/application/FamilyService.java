package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.dto.command.NewFamily;
import com.yakmeogeotgae.family.dto.command.RenameFamily;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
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
    private final InviteCodeManager inviteCodeManager;

    public Family createFamily(Long memberId, NewFamily newFamily) {
        Family family = familyManager.create(memberId, newFamily.name());

        log.info("[FamilyService] 가족 만들기 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public List<Family> findFamilies(Long memberId) {
        return familyReader.findJoinedBy(memberId);
    }

    public Family renameFamily(Long memberId, RenameFamily renameFamily) {
        Family family = familyManager.rename(renameFamily.familyId(), memberId, renameFamily.name());

        log.info("[FamilyService] 가족 이름 변경 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public void deleteFamily(Long memberId, Long familyId) {
        familyManager.delete(familyId, memberId);
        inviteCodeManager.delete(familyId);

        log.info("[FamilyService] 가족 삭제 - familyId={}, memberId={}", familyId, memberId);
    }

}
