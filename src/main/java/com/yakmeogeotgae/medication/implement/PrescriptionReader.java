package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionReader {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    /** 그 약의 처방이 있는지 확인한다. 종료한 처방도 센다(RX-19). */
    public boolean existsByMedicine(Long medicineId) {
        return prescriptionRepository.existsByMedicineIdAndStatus(medicineId, EntityStatus.ACTIVE);
    }

    /** 처방의 복용 시각을 이른 시각부터 찾는다. */
    public List<DoseTime> findDoseTimes(Long prescriptionId) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatusOrderByDoseTime_TimeAsc(prescriptionId, EntityStatus.ACTIVE)
            .stream()
            .map(PrescriptionDoseTime::getDoseTime)
            .toList();
    }

}
