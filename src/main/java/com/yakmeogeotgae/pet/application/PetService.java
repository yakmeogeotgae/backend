package com.yakmeogeotgae.pet.application;

import com.yakmeogeotgae.family.implement.FamilyValidator;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.dto.command.NewPet;
import com.yakmeogeotgae.pet.dto.command.UpdatePet;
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

    private final FamilyValidator familyValidator;
    private final PetManager petManager;
    private final PetReader petReader;

    public Pet registerPet(Long memberId, Long familyId, NewPet newPet) {
        familyValidator.validateMember(familyId, memberId);

        Pet pet = petManager.register(familyId, newPet);

        log.info("[PetService] 반려동물 등록 - petId={}, familyId={}, memberId={}", pet.getId(), familyId, memberId);

        return pet;
    }

    public List<Pet> findPets(Long memberId, Long familyId) {
        familyValidator.validateMember(familyId, memberId);

        return petReader.findByFamily(familyId);
    }

    public Pet updatePet(Long memberId, Long familyId, UpdatePet updatePet) {
        familyValidator.validateMember(familyId, memberId);

        Pet pet = petManager.update(familyId, updatePet);

        log.info("[PetService] 반려동물 정보 수정 - petId={}, familyId={}, memberId={}", pet.getId(), familyId, memberId);

        return pet;
    }

    public void deletePet(Long memberId, Long familyId, Long petId) {
        familyValidator.validateLeader(familyId, memberId);

        petManager.delete(familyId, petId);

        log.info("[PetService] 반려동물 삭제 - petId={}, familyId={}, memberId={}", petId, familyId, memberId);
    }

    public Pet sendPetToStar(Long memberId, Long familyId, Long petId) {
        familyValidator.validateLeader(familyId, memberId);

        Pet pet = petManager.sendToStar(familyId, petId);

        log.info("[PetService] 반려동물 별로 보내기 - petId={}, familyId={}, memberId={}", petId, familyId, memberId);

        return pet;
    }

    public List<Pet> findStarPets(Long memberId, Long familyId) {
        familyValidator.validateMember(familyId, memberId);

        return petReader.findInStarByFamily(familyId);
    }

    public void bringPetBack(Long memberId, Long familyId, Long petId) {
        familyValidator.validateLeader(familyId, memberId);

        petManager.bringBack(familyId, petId);

        log.info("[PetService] 반려동물 되돌리기 - petId={}, familyId={}, memberId={}", petId, familyId, memberId);
    }

}
