package com.yakmeogeotgae.family.application.dto;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.member.domain.Member;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

/** 가족과 그 가족의 구성원인 회원. 응답에 담을 값은 표현 계층이 고른다. */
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
