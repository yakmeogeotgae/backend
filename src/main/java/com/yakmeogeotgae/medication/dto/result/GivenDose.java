package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.pet.domain.Pet;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record GivenDose(
    Long familyId,
    String petName,
    String medicineName
) {

    public static GivenDose of(Pet pet, Medicine medicine) {
        return GivenDose.builder()
            .familyId(pet.getFamilyId())
            .petName(pet.getName().value())
            .medicineName(medicine.getName().value())
            .build();
    }

}
