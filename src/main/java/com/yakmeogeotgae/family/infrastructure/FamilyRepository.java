package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.Family;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, Long> {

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
