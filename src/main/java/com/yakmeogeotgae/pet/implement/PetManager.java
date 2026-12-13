package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.pet.input.NewPet;
import com.yakmeogeotgae.pet.input.UpdatePet;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PetManager {

    private final PetRepository petRepository;
    private final PetReader petReader;
    private final ApplicationEventPublisher eventPublisher;

    /** 반려동물을 가족에 등록한다. 같은 가족에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-PET-3). */
    public Pet register(Long familyId, NewPet newPet) {
        PetName petName = new PetName(newPet.name());

        if (petRepository.existsByFamilyIdAndNameIgnoreCase(familyId, petName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        return petRepository.save(Pet.register(familyId, newPet.type(), petName, newPet.icon()));
    }

    /** 반려동물의 정보를 수정한다. 같은 가족의 다른 반려동물에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-PET-3). */
    @Transactional
    public Pet update(Long familyId, UpdatePet updatePet) {
        Pet pet = petReader.findInFamily(familyId, updatePet.petId());
        PetName petName = new PetName(updatePet.name());

        if (petRepository.existsOtherByFamilyIdAndNameIgnoreCase(
            familyId,
            updatePet.petId(),
            petName.value(),
            EntityStatus.ACTIVE
        )) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        pet.update(updatePet.type(), petName, updatePet.icon());

        return pet;
    }

    /** 반려동물을 삭제하고 삭제한 것을 알린다. 알림을 받는 곳은 같은 트랜잭션에서 처리한다(ADR-0021). */
    @Transactional
    public void delete(Long familyId, Long petId) {
        Pet pet = petReader.findInFamily(familyId, petId);

        pet.delete(LocalDateTime.now());
        eventPublisher.publishEvent(new PetDeleted(petId));
    }

    /** 가족과 함께 있는 반려동물을 별로 보내고 보낸 것을 알린다. 이미 별로 보낸 반려동물이면 거절한다. 알림을 받는 곳은 같은 트랜잭션에서 처리한다(ADR-0021). */
    @Transactional
    public Pet sendToStar(Long familyId, Long petId) {
        Pet pet = petReader.findInFamily(familyId, petId);

        pet.sendToStar(LocalDateTime.now());
        eventPublisher.publishEvent(new PetSentToStar(petId, pet.getSentToStarAt()));

        return pet;
    }

    /** 별로 보낸 것을 되돌린다. 별로 보내지 않은 반려동물이면 거절한다. */
    @Transactional
    public void bringBack(Long familyId, Long petId) {
        Pet pet = petReader.findInStar(familyId, petId);

        pet.bringBack();
    }

}
