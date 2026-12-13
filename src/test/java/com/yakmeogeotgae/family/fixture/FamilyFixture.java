package com.yakmeogeotgae.family.fixture;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import org.springframework.test.util.ReflectionTestUtils;

public final class FamilyFixture {

    private Long id;
    private String name = "기본 가족";
    private Long leaderId = 1L;

    private FamilyFixture() {
    }

    public static FamilyFixture family() {
        return new FamilyFixture();
    }

    /** 저장하지 않고 id가 있는 가족이 필요할 때 쓴다. 저장할 가족에는 쓰지 않는다. */
    public FamilyFixture id(Long id) {
        this.id = id;
        return this;
    }

    public FamilyFixture name(String name) {
        this.name = name;
        return this;
    }

    public FamilyFixture leaderId(Long leaderId) {
        this.leaderId = leaderId;
        return this;
    }

    public Family create() {
        Family family = Family.create(new FamilyName(name), leaderId);

        if (id != null) {
            ReflectionTestUtils.setField(family, "id", id);
        }

        return family;
    }

    /** 가족장인 회원과 가족만 저장한다. 구성원 기록은 만들지 않는다. */
    public static Family saveFamily(MemberRepository memberRepository, FamilyRepository familyRepository) {
        Long leaderId = MemberFixture.saveMember(memberRepository).getId();

        return familyRepository.saveAndFlush(
            family()
                .leaderId(leaderId)
                .create()
        );
    }

    /** 가족과 가족장의 구성원 기록을 서버가 만드는 방식으로 만든다. */
    public static Family createFamily(FamilyManager familyManager, Long leaderId) {
        return familyManager.create(leaderId, "우리 가족");
    }

}
