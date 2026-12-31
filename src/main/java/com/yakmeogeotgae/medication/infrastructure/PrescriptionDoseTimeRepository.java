package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PrescriptionDoseTimeRepository extends JpaRepository<PrescriptionDoseTime, Long> {

    List<PrescriptionDoseTime> findAllByPrescriptionIdInAndStatusOrderByDoseTime_TimeAsc(
        List<Long> prescriptionIds,
        EntityStatus status
    );

    List<PrescriptionDoseTime> findAllByPrescriptionIdAndStatus(Long prescriptionId, EntityStatus status);

    List<PrescriptionDoseTime> findAllByPrescriptionIdInAndStatus(List<Long> prescriptionIds, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM PrescriptionDoseTime doseTime
        WHERE doseTime.prescriptionId IN (
              SELECT prescription.id FROM Prescription prescription
              JOIN Pet pet ON pet.id = prescription.petId
              WHERE pet.familyId = :familyId
          )
        """)
    void deleteAllByFamilyId(Long familyId);

}
