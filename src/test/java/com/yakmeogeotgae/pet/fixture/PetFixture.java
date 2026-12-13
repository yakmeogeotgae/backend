package com.yakmeogeotgae.pet.fixture;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetName;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;

public final class PetFixture {

    private Long id;
    private Long familyId = 1L;
    private PetType type = PetType.DOG;
    private String name = "보리";
    private PetIcon icon = PetIcon.ICON_1;
    private LocalDateTime sentToStarAt;

    private PetFixture() {
    }

    public static PetFixture pet() {
        return new PetFixture();
    }

    /** 저장하지 않고 id가 있는 반려동물이 필요할 때 쓴다. 저장할 반려동물에는 쓰지 않는다. */
    public PetFixture id(Long id) {
        this.id = id;
        return this;
    }

    public PetFixture familyId(Long familyId) {
        this.familyId = familyId;
        return this;
    }

    public PetFixture type(PetType type) {
        this.type = type;
        return this;
    }

    public PetFixture name(String name) {
        this.name = name;
        return this;
    }

    public PetFixture icon(PetIcon icon) {
        this.icon = icon;
        return this;
    }

    /** 별로 보낸 반려동물로 만든다. */
    public PetFixture inStar() {
        this.sentToStarAt = LocalDateTime.of(2026, 12, 1, 9, 0);
        return this;
    }

    public Pet create() {
        Pet pet = Pet.register(familyId, type, new PetName(name), icon);

        if (sentToStarAt != null) {
            pet.sendToStar(sentToStarAt);
        }
        if (id != null) {
            ReflectionTestUtils.setField(pet, "id", id);
        }

        return pet;
    }

    public static Pet savePet(PetRepository petRepository, Long familyId) {
        return petRepository.saveAndFlush(
            pet()
                .familyId(familyId)
                .create()
        );
    }

    public static Pet savePet(PetRepository petRepository, Long familyId, String name) {
        return petRepository.saveAndFlush(
            pet()
                .familyId(familyId)
                .name(name)
                .create()
        );
    }

}
