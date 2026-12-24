package com.yakmeogeotgae.pet.infrastructure;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PetRepository extends JpaRepository<Pet, Long> {

    Optional<Pet> findByIdAndFamilyIdAndStatusAndLifeStatus(
        Long id,
        Long familyId,
        EntityStatus status,
        PetLifeStatus lifeStatus
    );

    Optional<Pet> findByIdAndFamilyIdAndStatus(Long id, Long familyId, EntityStatus status);

    List<Pet> findAllByFamilyIdAndStatusAndLifeStatus(Long familyId, EntityStatus status, PetLifeStatus lifeStatus);

    long countByFamilyIdAndStatusAndLifeStatus(Long familyId, EntityStatus status, PetLifeStatus lifeStatus);

    @Query("""
        SELECT COUNT(pet) > 0 FROM Pet pet
        WHERE pet.familyId = :familyId
          AND LOWER(pet.name.value) = LOWER(:name)
          AND pet.status = :status
        """)
    boolean existsByFamilyIdAndNameIgnoreCase(Long familyId, String name, EntityStatus status);

    @Query("""
        SELECT COUNT(pet) > 0 FROM Pet pet
        WHERE pet.familyId = :familyId
          AND pet.id <> :petId
          AND LOWER(pet.name.value) = LOWER(:name)
          AND pet.status = :status
        """)
    boolean existsOtherByFamilyIdAndNameIgnoreCase(Long familyId, Long petId, String name, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM Pet pet
        WHERE pet.familyId = :familyId
        """)
    void deleteAllByFamilyId(Long familyId);

}
