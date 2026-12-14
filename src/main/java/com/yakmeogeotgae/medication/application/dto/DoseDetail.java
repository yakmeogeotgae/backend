package com.yakmeogeotgae.medication.application.dto;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.pet.domain.Pet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;

/** 복용과 그 복용의 반려동물, 처방, 약, 지금의 상태. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseDetail(
    Dose dose,
    Pet pet,
    Prescription prescription,
    Medicine medicine,
    DoseProgressStatus progressStatus
) {

    /** 복용마다 그 처방과 반려동물, 약, 지금 시각의 상태를 잇는다. 복용의 순서를 지킨다. 복용의 처방과 반려동물, 약이 모두 있어야 한다. */
    public static List<DoseDetail> of(
        List<Dose> doses,
        List<Pet> pets,
        List<Prescription> prescriptions,
        List<Medicine> medicines,
        LocalDateTime now
    ) {
        Map<Long, Pet> petsById = pets.stream()
            .collect(Collectors.toMap(Pet::getId, Function.identity()));
        Map<Long, Prescription> prescriptionsById = prescriptions.stream()
            .collect(Collectors.toMap(Prescription::getId, Function.identity()));
        Map<Long, Medicine> medicinesById = medicines.stream()
            .collect(Collectors.toMap(Medicine::getId, Function.identity()));

        return doses.stream()
            .map(dose -> {
                Prescription prescription = prescriptionsById.get(dose.getPrescriptionId());

                return DoseDetail.builder()
                    .dose(dose)
                    .pet(petsById.get(prescription.getPetId()))
                    .prescription(prescription)
                    .medicine(medicinesById.get(prescription.getMedicineId()))
                    .progressStatus(dose.progressStatusAt(now))
                    .build();
            })
            .toList();
    }

}
