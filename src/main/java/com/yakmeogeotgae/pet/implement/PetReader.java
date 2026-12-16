package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PetReader {

    private final PetRepository petRepository;

    public Pet findInFamily(Long familyId, Long petId) {
        return petRepository
            .findByIdAndFamilyIdAndStatusAndLifeStatus(
                petId,
                familyId,
                EntityStatus.ACTIVE,
                PetLifeStatus.WITH_FAMILY
            )
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public List<Pet> findByFamily(Long familyId) {
        return petRepository
            .findAllByFamilyIdAndStatusAndLifeStatus(familyId, EntityStatus.ACTIVE, PetLifeStatus.WITH_FAMILY);
    }

    public Pet findInStar(Long familyId, Long petId) {
        return petRepository
            .findByIdAndFamilyIdAndStatusAndLifeStatus(petId, familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 고른 반려동물이 없으면({@code petId}가 {@code null}) 가족과 함께 있는 반려동물 모두를 찾고, 고르면 별로 보낸 반려동물이어도 찾는다. */
    public List<Pet> findForRecords(Long familyId, Long petId) {
        if (petId == null) {
            List<Pet> pets = findByFamily(familyId);

            return pets;
        }

        Pet pet = petRepository.findByIdAndFamilyIdAndStatus(petId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        return List.of(pet);
    }

    /** 별로 보냈거나 삭제한 반려동물도 있다. */
    public Pet findPrescribed(Long petId) {
        return petRepository.findById(petId).orElseThrow();
    }

    /** 별로 보냈거나 삭제한 반려동물도 있다. */
    public List<Pet> findPrescribed(List<Long> petIds) {
        return petRepository.findAllById(petIds);
    }

    public List<Pet> findInStarByFamily(Long familyId) {
        return petRepository
            .findAllByFamilyIdAndStatusAndLifeStatus(familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR);
    }

}
