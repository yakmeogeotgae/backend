package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InviteCodeRepository extends JpaRepository<InviteCode, Long> {

    Optional<InviteCode> findByFamilyIdAndStatus(Long familyId, EntityStatus status);

}
