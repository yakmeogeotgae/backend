package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionDoseTimeRepository extends JpaRepository<PrescriptionDoseTime, Long> {

    List<PrescriptionDoseTime> findAllByPrescriptionIdAndStatusOrderByDoseTime_TimeAsc(
        Long prescriptionId,
        EntityStatus status
    );

    List<PrescriptionDoseTime> findAllByPrescriptionIdInAndStatusOrderByDoseTime_TimeAsc(
        List<Long> prescriptionIds,
        EntityStatus status
    );

    List<PrescriptionDoseTime> findAllByPrescriptionIdAndStatus(Long prescriptionId, EntityStatus status);

    List<PrescriptionDoseTime> findAllByPrescriptionIdInAndStatus(List<Long> prescriptionIds, EntityStatus status);

}
