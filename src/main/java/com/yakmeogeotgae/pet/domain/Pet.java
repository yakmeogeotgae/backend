package com.yakmeogeotgae.pet.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 가족이 함께 돌보는 동물. 가족은 연관관계 없이 ID로만 가리킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Pet extends BaseEntity {

    @Column(nullable = false)
    private Long familyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PetType type;

    @Embedded
    private PetName name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PetIcon icon;

    public static Pet register(Long familyId, PetType type, PetName name, PetIcon icon) {
        Pet pet = new Pet();

        pet.familyId = requireNonNull(familyId, "familyId");
        pet.type = requireNonNull(type, "type");
        pet.name = requireNonNull(name, "name");
        pet.icon = requireNonNull(icon, "icon");

        return pet;
    }

    public void update(PetType type, PetName name, PetIcon icon) {
        requireNonNull(type, "type");
        requireNonNull(name, "name");
        requireNonNull(icon, "icon");

        this.type = type;
        this.name = name;
        this.icon = icon;
    }

}
