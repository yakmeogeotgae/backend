package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DoseRecordRepository extends JpaRepository<DoseRecord, Long> {

    Optional<DoseRecord> findByDoseIdAndStatus(Long doseId, EntityStatus status);

    List<DoseRecord> findAllByDoseIdInAndStatus(Collection<Long> doseIds, EntityStatus status);

    @Query("""
        SELECT COUNT(doseRecord) > 0 FROM DoseRecord doseRecord
        JOIN Dose dose ON dose.id = doseRecord.doseId
        WHERE dose.prescriptionId IN :prescriptionIds
          AND dose.status = :status
          AND doseRecord.status = :status
        """)
    boolean existsByPrescriptionIds(List<Long> prescriptionIds, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM DoseRecord doseRecord
        WHERE doseRecord.doseId IN (
              SELECT dose.id FROM Dose dose
              JOIN Prescription prescription ON prescription.id = dose.prescriptionId
              JOIN Pet pet ON pet.id = prescription.petId
              WHERE pet.familyId = :familyId
          )
        """)
    void deleteAllByFamilyId(Long familyId);

}
