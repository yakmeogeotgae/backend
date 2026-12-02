package com.yakmeogeotgae.member.infrastructure;

import com.yakmeogeotgae.member.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

}
