package com.yakmeogeotgae.family.fixture;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberRows;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;

public final class FamilyRows {

    private FamilyRows() {
    }

    /** 가족장인 회원과 가족만 저장한다. 구성원 기록은 만들지 않는다. */
    public static Family save(MemberRepository memberRepository, FamilyRepository familyRepository) {
        Long leaderId = MemberRows.save(memberRepository).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        );
    }

    /** 가족과 가족장의 구성원 기록을 서버가 만드는 방식으로 만든다. */
    public static Family create(FamilyManager familyManager, Long leaderId) {
        return familyManager.create(leaderId, "우리 가족");
    }

}
