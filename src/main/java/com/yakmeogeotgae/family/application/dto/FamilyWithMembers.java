package com.yakmeogeotgae.family.application.dto;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.member.domain.Member;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record FamilyWithMembers(
    Family family,
    List<Member> members
) {

    public static FamilyWithMembers of(Family family, List<Member> members) {
        return FamilyWithMembers.builder()
            .family(family)
            .members(members)
            .build();
    }

}
