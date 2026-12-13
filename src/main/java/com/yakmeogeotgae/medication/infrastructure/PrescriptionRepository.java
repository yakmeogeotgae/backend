package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    boolean existsByPetIdAndMedicineIdAndStatus(Long petId, Long medicineId, EntityStatus status);

    boolean existsByMedicineIdAndStatus(Long medicineId, EntityStatus status);

    Optional<Prescription> findByIdAndPetIdAndStatus(Long id, Long petId, EntityStatus status);

}
