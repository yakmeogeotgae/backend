package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PetManager {

    private final PetRepository petRepository;
    private final PetReader petReader;

    /** 반려동물을 가족에 등록한다. 같은 가족에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-PET-3). */
    public Pet register(Long familyId, PetType type, String name, PetIcon icon) {
        PetName petName = new PetName(name);

        if (petRepository.existsByFamilyIdAndNameIgnoreCase(familyId, petName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        return petRepository.save(Pet.register(familyId, type, petName, icon));
    }

    /** 반려동물의 정보를 수정한다. 같은 가족의 다른 반려동물에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-PET-3). */
    @Transactional
    public Pet update(Long familyId, Long petId, PetType type, String name, PetIcon icon) {
        Pet pet = petReader.findInFamily(familyId, petId);
        PetName petName = new PetName(name);

        if (petRepository
            .existsOtherByFamilyIdAndNameIgnoreCase(familyId, petId, petName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        pet.update(type, petName, icon);

        return pet;
    }

    @Transactional
    public void delete(Long familyId, Long petId) {
        Pet pet = petReader.findInFamily(familyId, petId);

        pet.delete(LocalDateTime.now());
    }

    /** 가족과 함께 있는 반려동물을 별로 보낸다. 이미 별로 보낸 반려동물이면 거절한다. */
    @Transactional
    public Pet sendToStar(Long familyId, Long petId) {
        Pet pet = petReader.findInFamily(familyId, petId);

        pet.sendToStar(LocalDateTime.now());

        return pet;
    }

    /** 별로 보낸 것을 되돌린다. 별로 보내지 않은 반려동물이면 거절한다. */
    @Transactional
    public void bringBack(Long familyId, Long petId) {
        Pet pet = petReader.findInStar(familyId, petId);

        pet.bringBack();
    }

}
