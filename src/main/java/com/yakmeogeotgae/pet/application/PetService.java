package com.yakmeogeotgae.pet.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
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

    private final FamilyReader familyReader;
    private final PetManager petManager;
    private final PetReader petReader;

    public Pet registerPet(Long memberId, Long familyId, NewPet newPet) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petManager.register(family.getId(), newPet);

        log.info("[PetService] 반려동물 등록 - petId={}, familyId={}, memberId={}", pet.getId(), family.getId(), memberId);

        return pet;
    }

    public List<Pet> findPets(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        List<Pet> pets = petReader.findByFamily(family.getId());

        return pets;
    }

    public Pet updatePet(Long memberId, Long familyId, UpdatePet updatePet) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petManager.update(family.getId(), updatePet);

        log.info("[PetService] 반려동물 정보 수정 - petId={}, familyId={}, memberId={}", pet.getId(), family.getId(), memberId);

        return pet;
    }

    public void deletePet(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        petManager.delete(family.getId(), petId);

        log.info("[PetService] 반려동물 삭제 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);
    }

    public Pet sendPetToStar(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        // NOTE: 별로 보내면 그 반려동물의 알림을 멈춘다(#8). 알림은 아직 멈추지 않는다.
        Pet pet = petManager.sendToStar(family.getId(), petId);

        log.info("[PetService] 반려동물 별로 보내기 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);

        return pet;
    }

    public List<Pet> findStarPets(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        List<Pet> pets = petReader.findInStarByFamily(family.getId());

        return pets;
    }

    public void bringPetBack(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        petManager.bringBack(family.getId(), petId);

        log.info("[PetService] 반려동물 되돌리기 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);
    }

}
