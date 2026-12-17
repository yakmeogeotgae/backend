package com.yakmeogeotgae.pet.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class PetReaderTest {

    private final PetReader petReader;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Test
    void 가족의_반려동물을_찾으면_함께_있는_반려동물만_있고_별로_보냈거나_삭제했거나_다른_가족의_반려동물은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        ).getId();
        var nabi = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
        ).getId();
        savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("별이")
                .inStar()
        );
        saveDeletedPet(
            PetFixture.pet()
                .familyId(familyId)
                .name("초코")
        );
        savePet(
            PetFixture.pet()
                .familyId(otherFamilyId)
                .name("콩이")
        );

        var pets = petReader.findByFamily(familyId);

        assertThat(pets).extracting(Pet::getId)
            .containsExactlyInAnyOrder(bori, nabi);
    }

    @Test
    void 가족과_함께_있는_반려동물_하나를_찾고_별로_보냈거나_삭제했거나_다른_가족의_반려동물이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var withFamily = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        ).getId();
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
        ).getId();
        var deleted = saveDeletedPet(
            PetFixture.pet()
                .familyId(familyId)
                .name("초코")
        ).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(otherFamilyId)
                .name("콩이")
        ).getId();

        assertThat(petReader.findInFamily(familyId, withFamily).getId()).isEqualTo(withFamily);
        for (Long petId : List.of(inStar, deleted, others)) {
            assertRejected(() -> petReader.findInFamily(familyId, petId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    @Covers("109:AC-2")
    @Test
    void 별로_보낸_반려동물을_찾으면_그_가족의_별로_보낸_반려동물만_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .type(PetType.CAT)
                .name("나비")
                .icon(PetIcon.ICON_2)
                .inStar()
        );
        savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        );
        var deleted = PetFixture.pet()
            .familyId(familyId)
            .name("초코")
            .inStar()
            .create();
        deleted.delete(LocalDateTime.now());
        petRepository.saveAndFlush(deleted);
        savePet(
            PetFixture.pet()
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
                .name("콩이")
                .inStar()
        );

        var pets = petReader.findInStarByFamily(familyId);

        assertThat(pets).extracting(Pet::getId, Pet::getType, pet -> pet.getName().value(), Pet::getIcon)
            .containsExactly(tuple(inStar.getId(), PetType.CAT, "나비", PetIcon.ICON_2));
    }

    @Test
    void 가족의_별로_보낸_반려동물_하나를_찾고_함께_있거나_삭제했거나_다른_가족의_반려동물이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var withFamily = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        ).getId();
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
        ).getId();
        var deleted = saveDeletedPet(
            PetFixture.pet()
                .familyId(familyId)
                .name("초코")
                .inStar()
        ).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(otherFamilyId)
                .name("콩이")
                .inStar()
        ).getId();

        assertThat(petReader.findInStar(familyId, inStar).getId()).isEqualTo(inStar);
        for (Long petId : List.of(withFamily, deleted, others)) {
            assertRejected(() -> petReader.findInStar(familyId, petId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    @Covers({"163:AC-7", "168:AC-10"})
    @Test
    void 기록을_볼_반려동물을_고르지_않으면_가족과_함께_있는_반려동물만_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        );
        savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
        );

        var pets = petReader.findForRecords(familyId, null);

        assertThat(pets).extracting(Pet::getId)
            .containsExactly(bori.getId());
    }

    @Test
    void 기록을_볼_반려동물을_고르면_별로_보냈어도_그_반려동물만_있고_삭제했거나_다른_가족의_반려동물이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("보리")
        );
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
        ).getId();
        var deleted = saveDeletedPet(
            PetFixture.pet()
                .familyId(familyId)
                .name("초코")
        ).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(otherFamilyId)
                .name("콩이")
        ).getId();

        assertThat(petReader.findForRecords(familyId, inStar)).extracting(Pet::getId)
            .containsExactly(inStar);
        for (Long petId : List.of(deleted, others)) {
            assertRejected(() -> petReader.findForRecords(familyId, petId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    private Pet saveDeletedPet(PetFixture fixture) {
        var pet = fixture.create();
        pet.delete(LocalDateTime.now());

        return petRepository.saveAndFlush(pet);
    }

    private Pet savePet(PetFixture fixture) {
        return petRepository.saveAndFlush(fixture.create());
    }

}
