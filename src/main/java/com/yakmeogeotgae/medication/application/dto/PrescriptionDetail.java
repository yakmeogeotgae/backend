package com.yakmeogeotgae.medication.application.dto;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;

/** 처방과 그 처방의 약, 복용 시각. 복용 시각은 이른 시각부터 있다. */
@Builder(access = AccessLevel.PRIVATE)
public record PrescriptionDetail(
    Prescription prescription,
    Medicine medicine,
    List<DoseTime> doseTimes
) {

    public static PrescriptionDetail of(Prescription prescription, Medicine medicine, List<DoseTime> doseTimes) {
        return PrescriptionDetail.builder()
            .prescription(prescription)
            .medicine(medicine)
            .doseTimes(doseTimes)
            .build();
    }

    /** 처방마다 그 약과 복용 시각을 잇는다. medicines에는 처방의 약이 모두 있어야 한다. */
    public static List<PrescriptionDetail> of(
        List<Prescription> prescriptions,
        List<Medicine> medicines,
        Map<Long, List<DoseTime>> doseTimesByPrescription
    ) {
        Map<Long, Medicine> medicinesById = medicines.stream()
            .collect(Collectors.toMap(Medicine::getId, Function.identity()));

        return prescriptions.stream()
            .map(
                prescription -> of(
                    prescription,
                    medicinesById.get(prescription.getMedicineId()),
                    doseTimesByPrescription.getOrDefault(prescription.getId(), List.of())
                )
            )
            .toList();
    }

}
