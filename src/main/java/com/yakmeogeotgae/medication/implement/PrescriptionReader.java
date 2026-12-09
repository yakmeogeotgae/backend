package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionReader {

    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    /** 처방의 복용 시각을 이른 시각부터 찾는다. */
    public List<DoseTime> findDoseTimes(Long prescriptionId) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatusOrderByDoseTime_TimeAsc(prescriptionId, EntityStatus.ACTIVE)
            .stream()
            .map(PrescriptionDoseTime::getDoseTime)
            .toList();
    }

}
