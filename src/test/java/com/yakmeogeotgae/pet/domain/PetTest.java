package com.yakmeogeotgae.pet.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class PetTest {

    @Covers({"107:AC-1", "R-PET-1", "R-PET-2"})
    @Test
    void 반려동물을_등록하면_받은_가족과_종류와_이름과_아이콘을_가진다() {
        PetName name = new PetName("보리");

        Pet pet = Pet.register(3L, PetType.DOG, name, PetIcon.ICON_1);

        assertThat(pet.getFamilyId()).isEqualTo(3L);
        assertThat(pet.getType()).isEqualTo(PetType.DOG);
        assertThat(pet.getName()).isEqualTo(name);
        assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_1);
    }

    @Covers({"108:AC-1", "R-PET-1", "R-PET-2"})
    @Test
    void 정보를_수정하면_새_종류와_새_이름과_새_아이콘을_가진다() {
        var pet = Pet.register(3L, PetType.DOG, new PetName("보리"), PetIcon.ICON_1);
        var newName = new PetName("나비");

        pet.update(PetType.CAT, newName, PetIcon.ICON_2);

        assertThat(pet.getType()).isEqualTo(PetType.CAT);
        assertThat(pet.getName()).isEqualTo(newName);
        assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
    }

    @Covers("109:AC-1")
    @Test
    void 등록한_반려동물은_함께_있음이고_별로_보낸_시각이_없다() {
        var pet = Pet.register(3L, PetType.DOG, new PetName("보리"), PetIcon.ICON_1);

        assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.WITH_FAMILY);
        assertThat(pet.getSentToStarAt()).isNull();
    }

    @Covers("109:AC-1")
    @Test
    void 별로_보내면_별로_보냄이_되고_받은_시각을_가진다() {
        var pet = Pet.register(3L, PetType.DOG, new PetName("보리"), PetIcon.ICON_1);
        var now = LocalDateTime.of(2026, 12, 8, 13, 27);

        pet.sendToStar(now);

        assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.IN_STAR);
        assertThat(pet.getSentToStarAt()).isEqualTo(now);
        assertThat(pet.isDeleted()).isFalse();
    }

    @Covers("109:AC-4")
    @Test
    void 되돌리면_함께_있음이_되고_별로_보낸_시각이_없다() {
        var pet = Pet.register(3L, PetType.DOG, new PetName("보리"), PetIcon.ICON_1);
        pet.sendToStar(LocalDateTime.of(2026, 12, 8, 13, 27));

        pet.bringBack();

        assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.WITH_FAMILY);
        assertThat(pet.getSentToStarAt()).isNull();
    }

}
