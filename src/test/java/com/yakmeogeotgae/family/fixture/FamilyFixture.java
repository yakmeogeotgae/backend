package com.yakmeogeotgae.family.fixture;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyName;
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

}
