package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PetReader {

    private final PetRepository petRepository;

    /** 가족의 반려동물을 찾는다. 순서는 보장하지 않는다. */
    public List<Pet> findByFamily(Long familyId) {
        return petRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);
    }

}
