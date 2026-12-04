package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, Long> {

    boolean existsByFamilyIdAndMemberIdAndStatus(Long familyId, Long memberId, EntityStatus status);

    List<FamilyMember> findAllByFamilyIdAndStatus(Long familyId, EntityStatus status);

}
