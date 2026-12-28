package com.yakmeogeotgae.pet.implement;

import com.yakmeogeotgae.family.domain.FamilyDeleted;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
import com.yakmeogeotgae.pet.dto.command.NewPet;
import com.yakmeogeotgae.pet.dto.command.UpdatePet;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PetManager {

    private static final int PET_LIMIT = 6;

    private final PetRepository petRepository;
    private final PetReader petReader;
    private final ApplicationEventPublisher eventPublisher;

    public Pet register(Long familyId, NewPet newPet) {
        PetName petName = new PetName(newPet.name());

        validatePetLimit(familyId);

        if (petRepository.existsByFamilyIdAndNameIgnoreCase(familyId, petName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PET_NAME_DUPLICATED);
        }

        return petRepository.save(Pet.register(familyId, newPet.type(), petName, newPet.icon()));
    }

    @Transactional
    public Pet update(Long familyId, UpdatePet updatePet) {
        Pet pet = petReader.findWithFamily(familyId, updatePet.petId());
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

    @Transactional
    public void delete(Long familyId, Long petId) {
        Pet pet = petReader.findWithFamily(familyId, petId);

        pet.delete(LocalDateTime.now());
        eventPublisher.publishEvent(new PetDeleted(petId));
    }

    @Transactional
    public Pet sendToStar(Long familyId, Long petId) {
        Pet pet = petReader.findWithFamily(familyId, petId);

        pet.sendToStar(LocalDateTime.now());
        eventPublisher.publishEvent(new PetSentToStar(petId, pet.getSentToStarAt()));

        return pet;
    }

    @Transactional
    public void bringBack(Long familyId, Long petId) {
        Pet pet = petReader.findInStar(familyId, petId);

        validatePetLimit(familyId);
        pet.bringBack();
    }

    /** 처방이 반려동물을 외래 키로 가리켜, 처방을 지운 다음에 지운다. */
    @EventListener
    @Order(3)
    @Transactional
    public void eraseAllOfFamily(FamilyDeleted familyDeleted) {
        petRepository.deleteAllByFamilyId(familyDeleted.familyId());
    }

    private void validatePetLimit(Long familyId) {
        if (petRepository.countByFamilyIdAndStatusAndLifeStatus(
            familyId,
            EntityStatus.ACTIVE,
            PetLifeStatus.WITH_FAMILY
        ) >= PET_LIMIT) {
            throw new CustomException(ErrorCode.PET_LIMIT_REACHED);
        }
    }

}
