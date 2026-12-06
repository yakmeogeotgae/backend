package com.yakmeogeotgae.pet.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.pet.application.dto.NewPet;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetManager;
import com.yakmeogeotgae.pet.implement.PetReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PetService {

    private final FamilyReader familyReader;
    private final PetManager petManager;
    private final PetReader petReader;

    public Pet registerPet(Long memberId, NewPet newPet) {
        Family family = familyReader.findAsMember(newPet.familyId(), memberId);
        Pet pet = petManager.register(family.getId(), newPet.type(), newPet.name(), newPet.icon());

        log.info("[PetService] 반려동물 등록 - petId={}, familyId={}, memberId={}", pet.getId(), family.getId(), memberId);

        return pet;
    }

    public List<Pet> findPets(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);

        return petReader.findByFamily(family.getId());
    }

}
