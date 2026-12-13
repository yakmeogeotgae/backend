package com.yakmeogeotgae.pet.fixture;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;

public final class PetRows {

    private PetRows() {
    }

    public static Pet save(PetRepository petRepository, Long familyId) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .create()
        );
    }

    public static Pet save(PetRepository petRepository, Long familyId, String name) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name(name)
                .create()
        );
    }

}
