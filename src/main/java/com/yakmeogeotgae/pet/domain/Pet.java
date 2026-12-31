package com.yakmeogeotgae.pet.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PetLifeStatus lifeStatus;

    private LocalDateTime sentToStarAt;

    public static Pet register(Long familyId, PetType type, PetName name, PetIcon icon) {
        Pet pet = new Pet();

        pet.familyId = requireNonNull(familyId, "familyId");
        pet.type = requireNonNull(type, "type");
        pet.name = requireNonNull(name, "name");
        pet.icon = requireNonNull(icon, "icon");
        pet.lifeStatus = PetLifeStatus.WITH_FAMILY;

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

    /** 삭제와 달리 지난 기록이 남는다. */
    public void sendToStar(LocalDateTime now) {
        requireNonNull(now, "now");

        this.lifeStatus = PetLifeStatus.IN_STAR;
        this.sentToStarAt = now;
    }

    public void bringBack() {
        this.lifeStatus = PetLifeStatus.WITH_FAMILY;
        this.sentToStarAt = null;
    }

}
