package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.pet.domain.Pet;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;

/** {@code unit}은 사람이 읽는 표기다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseToRemind(
    Long doseId,
    Long familyId,
    LocalDateTime scheduledAt,
    DoseProgressStatus progressStatus,
    String petName,
    String medicineName,
    BigDecimal amount,
    String unit
) {

    /** 기록이 없는 복용만 받는다. 복용의 처방과 반려동물, 약이 모두 있어야 한다. */
    public static List<DoseToRemind> of(
        List<Dose> doses,
        List<Prescription> prescriptions,
        List<Pet> pets,
        List<Medicine> medicines,
        LocalDateTime now
    ) {
        Map<Long, Prescription> prescriptionsById = prescriptions.stream()
            .collect(Collectors.toMap(prescription -> prescription.getId(), Function.identity()));
        Map<Long, Pet> petsById = pets.stream()
            .collect(Collectors.toMap(pet -> pet.getId(), Function.identity()));
        Map<Long, Medicine> medicinesById = medicines.stream()
            .collect(Collectors.toMap(medicine -> medicine.getId(), Function.identity()));

        return doses.stream()
            .map(dose -> {
                Prescription prescription = prescriptionsById.get(dose.getPrescriptionId());
                Pet pet = petsById.get(prescription.getPetId());
                Medicine medicine = medicinesById.get(prescription.getMedicineId());

                return DoseToRemind.builder()
                    .doseId(dose.getId())
                    .familyId(pet.getFamilyId())
                    .scheduledAt(dose.getScheduledAt())
                    .progressStatus(dose.progressStatusAt(now, null))
                    .petName(pet.getName().value())
                    .medicineName(medicine.getName().value())
                    .amount(dose.getAmount())
                    .unit(medicine.getUnit().getLabel())
                    .build();
            })
            .toList();
    }

    /** 비동기 작업이 실패하면 인자가 로그에 남아, 사용자가 쓴 이름을 뺀다. */
    @Override
    public String toString() {
        return "DoseToRemind[doseId=%d, familyId=%d, scheduledAt=%s]".formatted(doseId, familyId, scheduledAt);
    }

}
