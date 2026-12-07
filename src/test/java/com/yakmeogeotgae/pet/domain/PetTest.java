package com.yakmeogeotgae.pet.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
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

}
