package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface InviteCodeRepository extends JpaRepository<InviteCode, Long> {

    Optional<InviteCode> findByFamilyIdAndStatus(Long familyId, EntityStatus status);

    Optional<InviteCode> findByCodeAndStatus(String code, EntityStatus status);

    Optional<InviteCode> findByFamilyIdAndCodeAndStatus(Long familyId, String code, EntityStatus status);

    @Modifying
    @Query("""
        DELETE FROM InviteCode inviteCode
        WHERE inviteCode.familyId = :familyId
        """)
    void deleteAllByFamilyId(Long familyId);

}
