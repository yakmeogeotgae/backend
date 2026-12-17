package com.yakmeogeotgae.family.implement;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyValidator {

    private final FamilyReader familyReader;

    public void validateMember(Long familyId, Long memberId) {
        familyReader.findByMember(familyId, memberId);
    }

    public void validateLeader(Long familyId, Long memberId) {
        familyReader.findByLeader(familyId, memberId);
    }

}
