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

    private void savePet(Long familyId, String name) {
        petRepository.saveAndFlush(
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
