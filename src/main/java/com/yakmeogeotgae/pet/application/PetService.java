package com.yakmeogeotgae.pet.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.pet.application.dto.NewPet;
import com.yakmeogeotgae.pet.application.dto.UpdatePet;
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

    public Pet updatePet(Long memberId, UpdatePet updatePet) {
        Family family = familyReader.findAsMember(updatePet.familyId(), memberId);
        Pet pet = petManager
            .update(family.getId(), updatePet.petId(), updatePet.type(), updatePet.name(), updatePet.icon());

        log.info("[PetService] 반려동물 정보 수정 - petId={}, familyId={}, memberId={}", pet.getId(), family.getId(), memberId);

        return pet;
    }

    public void deletePet(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        petManager.delete(family.getId(), petId);

        log.info("[PetService] 반려동물 삭제 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);
    }

}
