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
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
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
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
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
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        savePet(
            PetFixture.pet()
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
        );

        var pets = petReader.findByFamily(familyId);

        assertThat(pets).isEmpty();
    }

    @Test
    void 가족의_반려동물_하나를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = savePet(
            PetFixture.pet()
                .familyId(familyId)
        );

        var found = petReader.findInFamily(familyId, bori.getId());

        assertThat(found.getId()).isEqualTo(bori.getId());
    }

    @Covers({"108:AC-8", "128:AC-4"})
    @Test
    void 없는_반려동물을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertRejected(() -> petReader.findInFamily(familyId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"108:AC-8", "128:AC-4"})
    @Test
    void 삭제한_반려동물을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var deleted = PetFixture.pet()
            .familyId(familyId)
            .create();
        deleted.delete(LocalDateTime.now());
        petRepository.saveAndFlush(deleted);

        assertRejected(() -> petReader.findInFamily(familyId, deleted.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"108:AC-8", "128:AC-4"})
    @Test
    void 다른_가족의_반려동물을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
        );

        assertRejected(() -> petReader.findInFamily(familyId, others.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("109:AC-1")
    @Test
    void 가족의_반려동물을_찾으면_별로_보낸_반려동물은_없다() {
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

        var pets = petReader.findByFamily(familyId);

        assertThat(pets).extracting(Pet::getId)
            .containsExactly(bori.getId());
    }

    @Covers({"109:AC-7", "R-PET-8", "128:AC-4"})
    @Test
    void 별로_보낸_반려동물을_가족의_반려동물_하나로_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
        );

        assertRejected(() -> petReader.findInFamily(familyId, inStar.getId()), ErrorCode.DEFAULT_NOT_FOUND);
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
    void 가족의_별로_보낸_반려동물_하나를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var inStar = savePet(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
        );

        var found = petReader.findInStar(familyId, inStar.getId());

        assertThat(found.getId()).isEqualTo(inStar.getId());
    }

    @Covers("109:AC-8")
    @Test
    void 별로_보내지_않은_반려동물을_별로_보낸_반려동물로_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = savePet(
            PetFixture.pet()
                .familyId(familyId)
        );

        assertRejected(() -> petReader.findInStar(familyId, bori.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("109:AC-9")
    @Test
    void 없는_반려동물을_별로_보낸_반려동물로_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertRejected(() -> petReader.findInStar(familyId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("109:AC-9")
    @Test
    void 삭제한_반려동물을_별로_보낸_반려동물로_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var deleted = PetFixture.pet()
            .familyId(familyId)
            .inStar()
            .create();
        deleted.delete(LocalDateTime.now());
        petRepository.saveAndFlush(deleted);

        assertRejected(() -> petReader.findInStar(familyId, deleted.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("109:AC-9")
    @Test
    void 다른_가족의_별로_보낸_반려동물을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
                .inStar()
        );

        assertRejected(() -> petReader.findInStar(familyId, others.getId()), ErrorCode.DEFAULT_NOT_FOUND);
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

    @Covers({"163:AC-6", "163:AC-8", "168:AC-11"})
    @Test
    void 기록을_볼_반려동물로_별로_보낸_반려동물을_고르면_그_반려동물만_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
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
        );

        var pets = petReader.findForRecords(familyId, inStar.getId());

        assertThat(pets).extracting(Pet::getId)
            .containsExactly(inStar.getId());
    }

    @Covers({"163:AC-12", "168:AC-14"})
    @Test
    void 기록을_볼_반려동물로_없는_반려동물을_고르면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertRejected(() -> petReader.findForRecords(familyId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"163:AC-12", "168:AC-14"})
    @Test
    void 기록을_볼_반려동물로_삭제한_반려동물을_고르면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var deleted = PetFixture.pet()
            .familyId(familyId)
            .create();
        deleted.delete(LocalDateTime.now());
        petRepository.saveAndFlush(deleted);

        assertRejected(() -> petReader.findForRecords(familyId, deleted.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"163:AC-12", "168:AC-14"})
    @Test
    void 기록을_볼_반려동물로_다른_가족의_반려동물을_고르면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var others = savePet(
            PetFixture.pet()
                .familyId(FamilyFixture.saveFamily(memberRepository, familyRepository).getId())
        );

        assertRejected(() -> petReader.findForRecords(familyId, others.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    private Pet savePet(PetFixture fixture) {
        return petRepository.saveAndFlush(fixture.create());
    }

}
