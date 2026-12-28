package com.yakmeogeotgae.pet.implement;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PetValidator {

    private final PetReader petReader;

    public void validateWithFamily(Long familyId, Long petId) {
        petReader.findWithFamily(familyId, petId);
    }

}
