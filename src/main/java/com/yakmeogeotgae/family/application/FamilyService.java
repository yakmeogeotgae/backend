package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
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

    public Family createFamily(Long memberId, NewFamily newFamily) {
        Family family = familyManager.create(memberId, newFamily.name());

        log.info("[FamilyService] 가족 만들기 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public List<Family> findFamilies(Long memberId) {
        return familyReader.findJoinedBy(memberId);
    }

}
