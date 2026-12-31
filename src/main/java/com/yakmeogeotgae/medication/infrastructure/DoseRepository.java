package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DoseRepository extends JpaRepository<Dose, Long> {

    @Query("""
        SELECT dose FROM Dose dose
        WHERE dose.prescriptionId IN :prescriptionIds
          AND dose.scheduledAt >= :from
          AND dose.scheduledAt < :until
          AND dose.status = :status
        ORDER BY dose.scheduledAt, dose.id
        """)
    List<Dose> findScheduledBetween(
        List<Long> prescriptionIds,
        LocalDateTime from,
        LocalDateTime until,
        EntityStatus status
    );

    @Query("""
        SELECT dose FROM Dose dose
        JOIN Prescription prescription ON prescription.id = dose.prescriptionId
        WHERE prescription.petId IN :petIds
          AND dose.scheduledAt >= :from
          AND dose.scheduledAt < :until
          AND dose.status = :status
          AND prescription.status = :status
        ORDER BY dose.scheduledAt, dose.id
        """)
    List<Dose> findScheduledBetweenOfPets(
        List<Long> petIds,
        LocalDateTime from,
        LocalDateTime until,
        EntityStatus status
    );

    @Query("""
        SELECT dose FROM Dose dose
        WHERE dose.prescriptionId = :prescriptionId
          AND dose.scheduledAt > :time
          AND dose.status = :status
          AND NOT EXISTS (
              SELECT doseRecord.id FROM DoseRecord doseRecord
              WHERE doseRecord.doseId = dose.id
                AND doseRecord.status = :status
          )
        """)
    List<Dose> findUnrecordedAfter(
        Long prescriptionId,
        LocalDateTime time,
        EntityStatus status
    );

    @Query("""
        SELECT dose FROM Dose dose
        WHERE dose.prescriptionId IN :prescriptionIds
          AND dose.scheduledAt >= :from
          AND dose.status = :status
          AND NOT EXISTS (
              SELECT doseRecord.id FROM DoseRecord doseRecord
              WHERE doseRecord.doseId = dose.id
                AND doseRecord.status = :status
          )
        """)
    List<Dose> findUnrecordedScheduledFrom(
        List<Long> prescriptionIds,
        LocalDateTime from,
        EntityStatus status
    );

    @Query("""
        SELECT dose AS dose, pet AS pet, medicine AS medicine FROM Dose dose
        JOIN Prescription prescription ON prescription.id = dose.prescriptionId
        JOIN Medicine medicine ON medicine.id = prescription.medicineId
        JOIN Pet pet ON pet.id = prescription.petId
        WHERE dose.scheduledAt IN :scheduledAts
          AND prescription.progressStatus = :progressStatus
          AND dose.status = :status
          AND prescription.status = :status
          AND pet.status = :status
          AND NOT EXISTS (
              SELECT doseRecord.id FROM DoseRecord doseRecord
              WHERE doseRecord.doseId = dose.id
                AND doseRecord.status = :status
          )
        ORDER BY dose.scheduledAt, dose.id
        """)
    List<DoseWithPetAndMedicine> findUnrecordedScheduledAt(
        List<LocalDateTime> scheduledAts,
        PrescriptionProgressStatus progressStatus,
        EntityStatus status
    );

    @Query("""
        SELECT dose AS dose, pet AS pet, prescription AS prescription FROM Dose dose
        JOIN Prescription prescription ON prescription.id = dose.prescriptionId
        JOIN Pet pet ON pet.id = prescription.petId
        WHERE dose.id = :doseId
          AND pet.familyId = :familyId
          AND pet.lifeStatus = :petLifeStatus
          AND dose.status = :status
          AND prescription.status = :status
          AND pet.status = :status
        """)
    Optional<DoseWithPetAndPrescription> findInFamilyByPetLifeStatus(
        Long doseId,
        Long familyId,
        PetLifeStatus petLifeStatus,
        EntityStatus status
    );

    List<Dose> findAllByPrescriptionIdInAndStatus(List<Long> prescriptionIds, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT dose FROM Dose dose
        JOIN Prescription prescription ON prescription.id = dose.prescriptionId
        JOIN Pet pet ON pet.id = prescription.petId
        WHERE dose.id = :doseId
          AND pet.familyId = :familyId
          AND dose.status = :status
          AND prescription.status = :status
          AND pet.status = :status
        """)
    Optional<Dose> findForUpdateInFamily(Long doseId, Long familyId, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM Dose dose
        WHERE dose.prescriptionId IN (
              SELECT prescription.id FROM Prescription prescription
              JOIN Pet pet ON pet.id = prescription.petId
              WHERE pet.familyId = :familyId
          )
        """)
    void deleteAllByFamilyId(Long familyId);

}
