package com.yakmeogeotgae.pet.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class PetManagerTest {

    private final PetManager petManager;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers({"107:AC-1", "107:AC-2", "R-PET-2"})
    @Test
    void 반려동물을_등록하면_가족과_종류와_정리한_이름과_아이콘이_남는다() {
        var familyId = saveFamily();

        var registered = petManager.register(familyId, PetType.CAT, "  나비  ", PetIcon.ICON_2);

        assertThat(petRepository.findAll()).singleElement().satisfies(pet -> {
            assertThat(pet.getId()).isEqualTo(registered.getId());
            assertThat(pet.getFamilyId()).isEqualTo(familyId);
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getName().value()).isEqualTo("나비");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
        });
    }

    @Covers({"107:AC-5", "R-PET-3"})
    @ParameterizedTest
    @ValueSource(strings = {"Bori", "bori", "BORI"})
    void 같은_가족에_같은_이름이나_대소문자만_다른_이름의_반려동물이_있으면_거절하고_새로_남지_않는다(String name) {
        var familyId = saveFamily();
        savePet(familyId, "Bori");

        assertThatThrownBy(() -> petManager.register(familyId, PetType.DOG, name, PetIcon.ICON_1))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PET_NAME_DUPLICATED)
            );
        assertThat(petRepository.count()).isOne();
    }

    @Covers({"107:AC-6", "R-PET-3"})
    @Test
    void 다른_가족에_같은_이름의_반려동물이_있어도_등록한다() {
        savePet(saveFamily(), "보리");
        var familyId = saveFamily();

        petManager.register(familyId, PetType.DOG, "보리", PetIcon.ICON_1);

        assertThat(petRepository.findAll()).extracting(Pet::getFamilyId)
            .contains(familyId)
            .hasSize(2);
    }

    @Covers("108:AC-1")
    @Test
    void 정보를_수정하면_새_종류와_정리한_새_이름과_새_아이콘이_남는다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리").getId();

        petManager.update(familyId, petId, PetType.CAT, "  나비  ", PetIcon.ICON_2);

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getName().value()).isEqualTo("나비");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
        });
    }

    @Covers("108:AC-2")
    @Test
    void 이름은_그대로_두고_종류와_아이콘만_수정하면_남는다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리").getId();

        petManager.update(familyId, petId, PetType.CAT, "보리", PetIcon.ICON_2);

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
        });
    }

    @Covers({"108:AC-4", "R-PET-3"})
    @ParameterizedTest
    @ValueSource(strings = {"Bori", "BORI"})
    void 다른_반려동물과_같은_이름이나_대소문자만_다른_이름으로_수정하면_거절하고_값이_바뀌지_않는다(String name) {
        var familyId = saveFamily();
        savePet(familyId, "Bori");
        var petId = savePet(familyId, "나비").getId();

        assertThatThrownBy(() -> petManager.update(familyId, petId, PetType.CAT, name, PetIcon.ICON_2))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PET_NAME_DUPLICATED)
            );
        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.DOG);
            assertThat(pet.getName().value()).isEqualTo("나비");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_1);
        });
    }

    @Covers("R-PET-3")
    @Test
    void 다른_가족의_반려동물_이름으로는_수정한다() {
        savePet(saveFamily(), "콩이");
        var familyId = saveFamily();
        var petId = savePet(familyId, "나비").getId();

        petManager.update(familyId, petId, PetType.DOG, "콩이", PetIcon.ICON_1);

        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getName().value()).isEqualTo("콩이"));
    }

    @Covers("R-PET-3")
    @Test
    void 삭제한_반려동물의_이름으로는_수정한다() {
        var familyId = saveFamily();
        petManager.delete(familyId, savePet(familyId, "보리").getId());
        var petId = savePet(familyId, "나비").getId();

        petManager.update(familyId, petId, PetType.DOG, "보리", PetIcon.ICON_1);

        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getName().value()).isEqualTo("보리"));
    }

    @Covers("108:AC-5")
    @Test
    void 반려동물을_삭제하면_삭제_상태로_남는다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리").getId();

        petManager.delete(familyId, petId);

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> assertThat(pet.isDeleted()).isTrue());
    }

    @Covers("108:AC-8")
    @Test
    void 다른_가족의_반려동물을_수정하면_리소스를_찾을_수_없다고_거절하고_값이_바뀌지_않는다() {
        var familyId = saveFamily();
        var othersPetId = savePet(saveFamily(), "보리").getId();

        assertThatThrownBy(() -> petManager.update(familyId, othersPetId, PetType.CAT, "나비", PetIcon.ICON_2))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(petRepository.findById(othersPetId))
            .hasValueSatisfying(pet -> assertThat(pet.getName().value()).isEqualTo("보리"));
    }

    @Covers("108:AC-8")
    @Test
    void 다른_가족의_반려동물을_삭제하면_리소스를_찾을_수_없다고_거절하고_삭제되지_않는다() {
        var familyId = saveFamily();
        var othersPetId = savePet(saveFamily(), "보리").getId();

        assertThatThrownBy(() -> petManager.delete(familyId, othersPetId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(petRepository.findById(othersPetId))
            .hasValueSatisfying(pet -> assertThat(pet.isDeleted()).isFalse());
    }

    @Covers({"108:AC-7", "R-PET-3"})
    @Test
    void 삭제한_반려동물의_이름으로_등록한다() {
        var familyId = saveFamily();
        petManager.delete(familyId, savePet(familyId, "보리").getId());

        var registered = petManager.register(familyId, PetType.DOG, "보리", PetIcon.ICON_1);

        assertThat(registered.getId()).isNotNull();
    }

    private Pet savePet(Long familyId, String name) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name(name)
                .create()
        );
    }

    private Long saveFamily() {
        Long leaderId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
