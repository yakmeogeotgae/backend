package com.yakmeogeotgae.medication.application.dto;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.implement.dto.DoseRecordSummary;
import com.yakmeogeotgae.pet.domain.Pet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;

/** 기록이 없는 복용은 {@code record}가 null이다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseDetail(
    Dose dose,
    Pet pet,
    Prescription prescription,
    Medicine medicine,
    DoseProgressStatus progressStatus,
    DoseRecordSummary record
) {

    /** 복용의 처방과 반려동물, 약이 모두 있어야 한다. 기록은 복용 id로 찾는다. */
    public static List<DoseDetail> of(
        List<Dose> doses,
        List<Pet> pets,
        List<Prescription> prescriptions,
        List<Medicine> medicines,
        Map<Long, DoseRecordSummary> records,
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
                DoseRecordSummary record = records.get(dose.getId());
                DoseRecordType recordType = record == null ? null : record.type();
                DoseProgressStatus progressStatus = dose.progressStatusAt(now, recordType);

                return DoseDetail.builder()
                    .dose(dose)
                    .pet(petsById.get(prescription.getPetId()))
                    .prescription(prescription)
                    .medicine(medicinesById.get(prescription.getMedicineId()))
                    .progressStatus(progressStatus)
                    .record(record)
                    .build();
            })
            .toList();
    }

}
