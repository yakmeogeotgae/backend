package com.yakmeogeotgae.pet.infrastructure;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PetRepository extends JpaRepository<Pet, Long> {

    List<Pet> findAllByFamilyIdAndStatus(Long familyId, EntityStatus status);

    @Query("""
        SELECT COUNT(pet) > 0 FROM Pet pet
        WHERE pet.familyId = :familyId
          AND LOWER(pet.name.value) = LOWER(:name)
          AND pet.status = :status
        """)
    boolean existsByFamilyIdAndNameIgnoreCase(Long familyId, String name, EntityStatus status);

}
