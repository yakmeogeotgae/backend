package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, Long> {

    Optional<Family> findByIdAndStatus(Long id, EntityStatus status);

    @Query("""
        SELECT family FROM Family family
        WHERE family.status = com.yakmeogeotgae.shared.entity.EntityStatus.ACTIVE
          AND family.id IN (
              SELECT member.familyId FROM FamilyMember member
              WHERE member.memberId = :memberId
                AND member.status = com.yakmeogeotgae.shared.entity.EntityStatus.ACTIVE
          )
        """)
    List<Family> findJoinedBy(Long memberId);

}
