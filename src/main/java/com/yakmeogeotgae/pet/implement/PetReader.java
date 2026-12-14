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

    /** ID의 반려동물을 찾는다. 가족을 가리지 않고, 별로 보낸 반려동물도 있다. 순서는 보장하지 않는다. */
    public List<Pet> findByIds(List<Long> petIds) {
        return petRepository.findAllByIdInAndStatus(petIds, EntityStatus.ACTIVE);
    }

    /** 가족의 별로 보낸 반려동물 하나를 찾는다. 없거나 다른 가족의 반려동물이거나 별로 보내지 않은 반려동물이면 거절한다. */
    public Pet findInStar(Long familyId, Long petId) {
        return petRepository
            .findByIdAndFamilyIdAndStatusAndLifeStatus(petId, familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 가족의 별로 보낸 반려동물을 찾는다. 순서는 보장하지 않는다. */
    public List<Pet> findInStarByFamily(Long familyId) {
        return petRepository
            .findAllByFamilyIdAndStatusAndLifeStatus(familyId, EntityStatus.ACTIVE, PetLifeStatus.IN_STAR);
    }

}
