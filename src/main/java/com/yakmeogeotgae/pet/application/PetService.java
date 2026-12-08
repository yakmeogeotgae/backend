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
        // NOTE: 입력 DTO의 값을 하나씩 풀어 넘기는 것을 어떻게 할까? 구현 계층은 응용 계층의 DTO를 참조할 수 없다.
        // 후보: 지금대로 둔다 / 구현 계층에 값 묶음을 둔다 / 입력 DTO를 도메인 계층에 둔다(컨벤션을 바꿔야 한다).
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

    public Pet sendPetToStar(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        // NOTE: 별로 보내면 그 반려동물의 처방을 끝내고(#6), 기록하거나 건너뛰지 않은 복용을 없애고(#7),
        // 알림을 멈춘다(#8). 처방과 복용이 아직 없어 반려동물 상태만 바꾼다(PET-6, R-PET-4).
        Pet pet = petManager.sendToStar(family.getId(), petId);

        log.info("[PetService] 반려동물 별로 보내기 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);

        return pet;
    }

    public List<Pet> findStarPets(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);

        return petReader.findInStarByFamily(family.getId());
    }

    public void bringPetBack(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        petManager.bringBack(family.getId(), petId);

        log.info("[PetService] 반려동물 되돌리기 - petId={}, familyId={}, memberId={}", petId, family.getId(), memberId);
    }

}
