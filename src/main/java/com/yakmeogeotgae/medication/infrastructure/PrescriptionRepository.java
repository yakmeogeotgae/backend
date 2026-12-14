package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    Optional<Prescription> findByIdAndPetIdAndProgressStatusAndStatus(
        Long id,
        Long petId,
        PrescriptionProgressStatus progressStatus,
        EntityStatus status
    );

    boolean existsByPetIdAndMedicineIdAndProgressStatusAndStatus(
        Long petId,
        Long medicineId,
        PrescriptionProgressStatus progressStatus,
        EntityStatus status
    );

    boolean existsByMedicineIdAndStatus(Long medicineId, EntityStatus status);

    Optional<Prescription> findByIdAndPetIdAndStatus(Long id, Long petId, EntityStatus status);

    List<Prescription> findAllByPetIdAndStatus(Long petId, EntityStatus status);

    List<Prescription> findAllByPetIdInAndStatus(List<Long> petIds, EntityStatus status);

    List<Prescription> findAllByEndDateBeforeAndProgressStatusAndStatus(
        LocalDate date,
        PrescriptionProgressStatus progressStatus,
        EntityStatus status
    );

    List<Prescription> findAllByPetIdAndProgressStatusAndStatus(
        Long petId,
        PrescriptionProgressStatus progressStatus,
        EntityStatus status
    );

    @Query("""
        SELECT prescription FROM Prescription prescription
        JOIN Pet pet ON pet.id = prescription.petId
        JOIN Family family ON family.id = pet.familyId
        WHERE prescription.progressStatus = :progressStatus
          AND prescription.status = :status
          AND pet.status = :status
          AND family.status = :status
        """)
    List<Prescription> findByProgressStatus(PrescriptionProgressStatus progressStatus, EntityStatus status);

}
