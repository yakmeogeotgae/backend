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

    /** 가족과 함께 있는 반려동물 하나를 찾는다. 없거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 거절한다(R-PET-8). */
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

    /** 가족과 함께 있는 반려동물을 찾는다. 별로 보낸 반려동물은 없다. 순서는 보장하지 않는다. */
    public List<Pet> findByFamily(Long familyId) {
        return petRepository
            .findAllByFamilyIdAndStatusAndLifeStatus(familyId, EntityStatus.ACTIVE, PetLifeStatus.WITH_FAMILY);
    }

    /** 가족의 별로 보낸 반려동물 하나를 찾는다. 없거나 다른 가족의 반려동물이거나 별로 보내지 않은 반려동물이면 거절한다. */
    public Pet findInStar(Long familyId, Long petId) {
        return petRepository
            .findByIdAndFamilyIdAndStatusAndLifeStatus(petId, familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /**
     * 기록을 볼 반려동물을 찾는다. 고른 반려동물이 없으면 가족과 함께 있는 반려동물 모두이고, 고르면 별로 보낸 반려동물이어도 그 반려동물 하나다(PET-10). 고른 반려동물이 없거나
     * 다른 가족의 반려동물이면 거절한다. 순서는 보장하지 않는다.
     */
    public List<Pet> findForRecords(Long familyId, Long petId) {
        if (petId == null) {
            return findByFamily(familyId);
        }

        Pet pet = petRepository.findByIdAndFamilyIdAndStatus(petId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        return List.of(pet);
    }

    /** 가족의 별로 보낸 반려동물을 찾는다. 순서는 보장하지 않는다. */
    public List<Pet> findInStarByFamily(Long familyId) {
        return petRepository
            .findAllByFamilyIdAndStatusAndLifeStatus(familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR);
    }

}
