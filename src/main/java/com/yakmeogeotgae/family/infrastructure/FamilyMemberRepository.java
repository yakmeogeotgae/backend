package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.FamilyMember;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, Long> {

}
