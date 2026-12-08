package com.yakmeogeotgae.pet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.application.dto.NewPet;
import com.yakmeogeotgae.pet.application.dto.UpdatePet;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class PetServiceTest {

    private final PetService petService;
    private final PetRepository petRepository;
    private final FamilyManager familyManager;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("107:AC-1")
    @Test
    void 가족장이_반려동물을_등록하면_그_가족의_반려동물이_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);

        var pet = petService.registerPet(leaderId, newPet(familyId));

        assertThat(pet.getFamilyId()).isEqualTo(familyId);
        assertThat(petRepository.count()).isOne();
    }

    @Covers("107:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물을_등록하면_그_가족의_반려동물이_된다() {
        var familyId = createFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var pet = petService.registerPet(memberId, newPet(familyId));

        assertThat(pet.getFamilyId()).isEqualTo(familyId);
        assertThat(petRepository.count()).isOne();
    }

    @Covers("107:AC-9")
    @Test
    void 구성원이_아닌_회원이_반려동물을_등록하면_리소스를_찾을_수_없다고_거절하고_반려동물이_남지_않는다() {
        var familyId = createFamily(saveMember());
        var outsiderId = saveMember();

        assertRejectedAsNotFound(() -> petService.registerPet(outsiderId, newPet(familyId)));
        assertThat(petRepository.count()).isZero();
    }

    @Covers("107:AC-9")
    @Test
    void 삭제한_가족의_가족장이_반려동물_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        familyManager.delete(familyId);

        assertRejectedAsNotFound(() -> petService.findPets(leaderId, familyId));
    }

    @Covers("108:AC-1")
    @Test
    void 가족장이_반려동물의_정보를_수정하면_바뀐다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();

        var pet = petService.updatePet(leaderId, updatePet(familyId, petId, "나비"));

        assertThat(pet.getName().value()).isEqualTo("나비");
    }

    @Covers("108:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_정보를_수정하면_바뀐다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var pet = petService.updatePet(memberId, updatePet(familyId, petId, "나비"));

        assertThat(pet.getName().value()).isEqualTo("나비");
    }

    @Covers("108:AC-8")
    @Test
    void 구성원이_아닌_회원이_반려동물의_정보를_수정하면_리소스를_찾을_수_없다고_거절하고_바뀌지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        var outsiderId = saveMember();

        assertRejectedAsNotFound(() -> petService.updatePet(outsiderId, updatePet(familyId, petId, "나비")));
        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getName().value()).isEqualTo("보리"));
    }

    @Covers("108:AC-5")
    @Test
    void 가족장이_반려동물을_삭제하면_가족의_반려동물_목록에_없다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();

        petService.deletePet(leaderId, familyId, petId);

        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
    }

    @Covers({"108:AC-6", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_반려동물을_삭제하면_권한이_없다고_거절하고_삭제되지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertThatThrownBy(() -> petService.deletePet(memberId, familyId, petId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_FORBIDDEN)
            );
        assertThat(petService.findPets(leaderId, familyId)).hasSize(1);
    }

    @Covers("109:AC-1")
    @Test
    void 가족장이_반려동물을_별로_보내면_가족의_반려동물_목록에_없고_별로_보낸_반려동물_목록에_있다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();

        var sent = petService.sendPetToStar(leaderId, familyId, petId);

        assertThat(sent.getId()).isEqualTo(petId);
        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
        assertThat(petService.findStarPets(leaderId, familyId)).extracting(Pet::getId)
            .containsExactly(petId);
    }

    @Covers("109:AC-2")
    @Test
    void 가족장이_아닌_구성원도_별로_보낸_반려동물_목록을_본다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        petService.sendPetToStar(leaderId, familyId, petId);
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var starPets = petService.findStarPets(memberId, familyId);

        assertThat(starPets).extracting(Pet::getId)
            .containsExactly(petId);
    }

    @Covers("109:AC-3")
    @Test
    void 별로_보낸_반려동물이_없는_가족의_별로_보낸_반려동물_목록은_빈_목록이다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        petService.registerPet(leaderId, newPet(familyId));

        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers("109:AC-9")
    @Test
    void 구성원이_아닌_회원이_별로_보낸_반려동물_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = createFamily(saveMember());
        var outsiderId = saveMember();

        assertRejectedAsNotFound(() -> petService.findStarPets(outsiderId, familyId));
    }

    @Covers({"109:AC-5", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_반려동물을_별로_보내면_권한이_없다고_거절하고_가족의_반려동물_목록에_그대로_있다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejectedAsForbidden(() -> petService.sendPetToStar(memberId, familyId, petId));
        assertThat(petService.findPets(leaderId, familyId)).hasSize(1);
        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers("109:AC-4")
    @Test
    void 가족장이_별로_보낸_반려동물을_되돌리면_가족의_반려동물_목록에_있고_별로_보낸_반려동물_목록에_없다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        petService.sendPetToStar(leaderId, familyId, petId);

        petService.bringPetBack(leaderId, familyId, petId);

        assertThat(petService.findPets(leaderId, familyId)).extracting(Pet::getId)
            .containsExactly(petId);
        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers({"109:AC-5", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_별로_보낸_반려동물을_되돌리면_권한이_없다고_거절하고_별로_보낸_반려동물_목록에_그대로_있다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = petService.registerPet(leaderId, newPet(familyId)).getId();
        petService.sendPetToStar(leaderId, familyId, petId);
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejectedAsForbidden(() -> petService.bringPetBack(memberId, familyId, petId));
        assertThat(petService.findStarPets(leaderId, familyId)).hasSize(1);
        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
    }

    private void assertRejectedAsForbidden(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_FORBIDDEN)
            );
    }

    private UpdatePet updatePet(Long familyId, Long petId, String name) {
        return UpdatePet.of(familyId, petId, PetType.CAT, name, PetIcon.ICON_2);
    }

    private void assertRejectedAsNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private NewPet newPet(Long familyId) {
        return NewPet.of(familyId, PetType.DOG, "보리", PetIcon.ICON_1);
    }

    private Long createFamily(Long leaderId) {
        return familyManager.create(leaderId, "우리 가족").getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
