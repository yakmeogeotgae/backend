package com.yakmeogeotgae.pet.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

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
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class PetReaderTest {

    private final PetReader petReader;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("107:AC-7")
    @Test
    void 가족의_반려동물을_모두_찾고_다른_가족의_반려동물은_찾지_않는다() {
        var familyId = saveFamily();
        var bori = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .type(PetType.DOG)
                .name("보리")
                .icon(PetIcon.ICON_1)
        );
        var nabi = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .type(PetType.CAT)
                .name("나비")
                .icon(PetIcon.ICON_2)
        );
        savePet(
            PetFixture.pet()
                .familyId(saveFamily())
                .name("콩이")
        );

        var pets = petReader.findByFamily(familyId);

        assertThat(pets).extracting(Pet::getId, Pet::getType, pet -> pet.getName().value(), Pet::getIcon)
            .containsExactlyInAnyOrder(
                tuple(bori.getId(), PetType.DOG, "보리", PetIcon.ICON_1),
                tuple(nabi.getId(), PetType.CAT, "나비", PetIcon.ICON_2)
            );
    }

    @Covers("107:AC-8")
    @Test
    void 반려동물을_등록하지_않은_가족은_빈_목록이다() {
        var familyId = saveFamily();
        savePet(
            PetFixture.pet()
                .familyId(saveFamily())
        );

        var pets = petReader.findByFamily(familyId);

        assertThat(pets).isEmpty();
    }

    private Pet savePet(PetFixture fixture) {
        return petRepository.saveAndFlush(fixture.create());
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
