package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    boolean existsByPetIdAndMedicineIdAndStatus(Long petId, Long medicineId, EntityStatus status);

    boolean existsByMedicineIdAndStatus(Long medicineId, EntityStatus status);

    List<Prescription> findAllByPetIdAndStatus(Long petId, EntityStatus status);

}
