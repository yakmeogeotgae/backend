package com.yakmeogeotgae.medication.application.dto;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

/** 처방과 그 처방의 복용 시각. 복용 시각은 이른 시각부터 있다. */
@Builder(access = AccessLevel.PRIVATE)
public record PrescriptionWithDoseTimes(
    Prescription prescription,
    List<DoseTime> doseTimes
) {

    public static PrescriptionWithDoseTimes of(Prescription prescription, List<DoseTime> doseTimes) {
        return PrescriptionWithDoseTimes.builder()
            .prescription(prescription)
            .doseTimes(doseTimes)
            .build();
    }

}
