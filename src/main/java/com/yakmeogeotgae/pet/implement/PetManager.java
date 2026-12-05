package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PetManager {

    private final PetRepository petRepository;

    /** 반려동물을 가족에 등록한다. 같은 가족에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-PET-3). */
    public Pet register(Long familyId, PetType type, String name, PetIcon icon) {
        PetName petName = new PetName(name);

        if (petRepository.existsByFamilyIdAndNameIgnoreCase(familyId, petName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        return petRepository.save(Pet.register(familyId, type, petName, icon));
    }

}
