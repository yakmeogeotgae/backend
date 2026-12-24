package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    @Query("""
        SELECT COUNT(medicine) > 0 FROM Medicine medicine
        WHERE medicine.familyId = :familyId
          AND LOWER(medicine.name.value) = LOWER(:name)
          AND medicine.status = :status
        """)
    boolean existsByFamilyIdAndNameIgnoreCase(Long familyId, String name, EntityStatus status);

    @Query("""
        SELECT COUNT(medicine) > 0 FROM Medicine medicine
        WHERE medicine.familyId = :familyId
          AND medicine.id <> :id
          AND LOWER(medicine.name.value) = LOWER(:name)
          AND medicine.status = :status
        """)
    boolean existsByFamilyIdAndNameIgnoreCaseAndIdNot(Long familyId, String name, Long id, EntityStatus status);

    Optional<Medicine> findByIdAndFamilyIdAndStatus(Long id, Long familyId, EntityStatus status);

    List<Medicine> findAllByFamilyIdAndStatus(Long familyId, EntityStatus status);

    long countByFamilyIdAndStatus(Long familyId, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM Medicine medicine
        WHERE medicine.familyId = :familyId
        """)
    void deleteAllByFamilyId(Long familyId);

}
