package com.yakmeogeotgae.pet.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.dto.command.NewPet;
import com.yakmeogeotgae.pet.dto.command.UpdatePet;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        var registered = petManager.register(familyId, NewPet.of(PetType.CAT, "  나비  ", PetIcon.ICON_2));

        assertThat(petRepository.findAll()).singleElement().satisfies(pet -> {
            assertThat(pet.getId()).isEqualTo(registered.getId());
            assertThat(pet.getFamilyId()).isEqualTo(familyId);
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getName().value()).isEqualTo("나비");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
        });
    }

    @Test
    void 같은_가족에_대소문자만_다른_이름의_반려동물이_있으면_별로_보냈어도_등록을_거절하고_새로_남지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        PetFixture.savePet(petRepository, familyId, "Bori");
        saveStarPet(familyId, "Nabi");

        for (String name : List.of("BORI", "NABI")) {
            assertRejected(
                () -> petManager.register(familyId, NewPet.of(PetType.DOG, name, PetIcon.ICON_1)),
                ErrorCode.PET_NAME_DUPLICATED
            );
        }
        assertThat(petRepository.count()).isEqualTo(2);
    }

    @Test
    void 같은_이름의_반려동물이_다른_가족에_있거나_삭제한_것뿐이면_등록한다() {
        PetFixture.savePet(petRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "보리");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        petManager.delete(familyId, PetFixture.savePet(petRepository, familyId, "보리").getId());
        PetFixture.savePet(petRepository, familyId, "나비");

        var registered = petManager.register(familyId, NewPet.of(PetType.DOG, "보리", PetIcon.ICON_1));

        assertThat(petRepository.findById(registered.getId())).get()
            .extracting(Pet::getFamilyId, Pet::isDeleted)
            .containsExactly(familyId, false);
    }

    @Test
    void 가족의_함께_있는_반려동물이_6마리이면_등록을_거절하고_5마리이면_등록한다() {
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        PetFixture.savePet(petRepository, otherFamilyId, "남의 보리");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveStarPet(familyId, "별");
        petManager.delete(familyId, PetFixture.savePet(petRepository, familyId, "삭제").getId());
        savePets(familyId, 5);

        petManager.register(familyId, NewPet.of(PetType.DOG, "여섯째", PetIcon.ICON_1));

        assertRejected(
            () -> petManager.register(familyId, NewPet.of(PetType.DOG, "일곱째", PetIcon.ICON_1)),
            ErrorCode.PET_LIMIT_REACHED
        );
        assertThat(petRepository.findAll()).extracting(pet -> pet.getName().value())
            .contains("여섯째")
            .doesNotContain("일곱째");
    }

    @Covers("108:AC-1")
    @Test
    void 정보를_수정하면_새_종류와_정리한_새_이름과_새_아이콘이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();

        petManager.update(familyId, UpdatePet.of(petId, PetType.CAT, "  나비  ", PetIcon.ICON_2));

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getName().value()).isEqualTo("나비");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_2);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"나비", "콩이", "보리"})
    void 지금의_이름이나_다른_가족의_반려동물의_이름이나_삭제한_반려동물의_이름으로는_수정한다(String name) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "나비").getId();
        PetFixture.savePet(petRepository, otherFamilyId, "콩이");
        petManager.delete(familyId, PetFixture.savePet(petRepository, familyId, "보리").getId());
        PetFixture.savePet(petRepository, familyId, "초코");

        petManager.update(familyId, UpdatePet.of(petId, PetType.CAT, name, PetIcon.ICON_2));

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.CAT);
            assertThat(pet.getName().value()).isEqualTo(name);
        });
    }

    @Test
    void 다른_반려동물과_대소문자만_다른_이름으로_수정하면_별로_보냈어도_거절하고_값이_바뀌지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        PetFixture.savePet(petRepository, familyId, "Bori");
        saveStarPet(familyId, "Nabi");
        var petId = PetFixture.savePet(petRepository, familyId, "콩이").getId();

        for (String name : List.of("BORI", "NABI")) {
            assertRejected(
                () -> petManager.update(familyId, UpdatePet.of(petId, PetType.CAT, name, PetIcon.ICON_2)),
                ErrorCode.PET_NAME_DUPLICATED
            );
        }
        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.DOG);
            assertThat(pet.getName().value()).isEqualTo("콩이");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_1);
        });
    }

    @Covers({"108:AC-5", "133:AC-1"})
    @Test
    void 반려동물을_삭제하면_삭제_상태로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();

        petManager.delete(familyId, petId);

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> assertThat(pet.isDeleted()).isTrue());
    }

    @Covers({"109:AC-1", "R-PET-6"})
    @Test
    void 반려동물을_별로_보내면_별로_보냄과_별로_보낸_시각이_남고_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var before = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);

        var sent = petManager.sendToStar(familyId, petId);

        assertThat(sent.getId()).isEqualTo(petId);
        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.IN_STAR);
            assertThat(pet.getSentToStarAt()).isBetween(before, LocalDateTime.now().plusNanos(1_000));
            assertThat(pet.isDeleted()).isFalse();
        });
    }

    @Covers("109:AC-8")
    @Test
    void 이미_별로_보낸_반려동물을_다시_별로_보내면_리소스를_찾을_수_없다고_거절하고_별로_보낸_시각이_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var inStar = saveStarPet(familyId, "보리");

        assertRejected(() -> petManager.sendToStar(familyId, inStar.getId()), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(petRepository.findById(inStar.getId())).hasValueSatisfying(pet -> {
            assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.IN_STAR);
            assertThat(pet.getSentToStarAt()).isEqualTo(inStar.getSentToStarAt());
        });
    }

    @Covers("109:AC-4")
    @Test
    void 별로_보낸_반려동물을_되돌리면_함께_있음이_남고_별로_보낸_시각이_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = saveStarPet(familyId, "보리").getId();

        petManager.bringBack(familyId, petId);

        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.WITH_FAMILY);
            assertThat(pet.getSentToStarAt()).isNull();
        });
    }

    @Test
    void 가족의_함께_있는_반려동물이_6마리이면_되돌리기를_거절하고_5마리이면_되돌린다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = saveStarPet(familyId, "별").getId();
        savePets(familyId, 5);
        var sixth = PetFixture.savePet(petRepository, familyId, "여섯째");

        assertRejected(() -> petManager.bringBack(familyId, petId), ErrorCode.PET_LIMIT_REACHED);
        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.IN_STAR));

        petManager.sendToStar(familyId, sixth.getId());
        petManager.bringBack(familyId, petId);

        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.WITH_FAMILY));
    }

    @Covers("109:AC-8")
    @Test
    void 별로_보내지_않은_반려동물을_되돌리면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();

        assertRejected(() -> petManager.bringBack(familyId, petId), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getLifeStatus()).isEqualTo(PetLifeStatus.WITH_FAMILY));
    }

    @Covers({"109:AC-7", "R-PET-8"})
    @Test
    void 별로_보낸_반려동물을_수정하면_리소스를_찾을_수_없다고_거절하고_값이_바뀌지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = saveStarPet(familyId, "보리").getId();

        assertRejected(
            () -> petManager.update(familyId, UpdatePet.of(petId, PetType.CAT, "나비", PetIcon.ICON_2)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> {
            assertThat(pet.getType()).isEqualTo(PetType.DOG);
            assertThat(pet.getName().value()).isEqualTo("보리");
            assertThat(pet.getIcon()).isEqualTo(PetIcon.ICON_1);
        });
    }

    @Covers({"109:AC-7", "R-PET-8"})
    @Test
    void 별로_보낸_반려동물을_삭제하면_리소스를_찾을_수_없다고_거절하고_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = saveStarPet(familyId, "보리").getId();

        assertRejected(() -> petManager.delete(familyId, petId), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(petRepository.findById(petId)).hasValueSatisfying(pet -> assertThat(pet.isDeleted()).isFalse());
    }

    private void savePets(Long familyId, int count) {
        for (int i = 1; i <= count; i++) {
            PetFixture.savePet(petRepository, familyId, "보리" + i);
        }
    }

    private Pet saveStarPet(Long familyId, String name) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name(name)
                .inStar()
                .create()
        );
    }

}
