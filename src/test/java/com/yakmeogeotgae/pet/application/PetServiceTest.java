package com.yakmeogeotgae.pet.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.dto.command.NewPet;
import com.yakmeogeotgae.pet.dto.command.UpdatePet;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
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
    void 가족장이_아닌_구성원도_반려동물을_등록하면_그_가족의_반려동물이_된다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var pet = petService.registerPet(memberId, familyId, newPet());

        assertThat(pet.getFamilyId()).isEqualTo(familyId);
        assertThat(petRepository.count()).isOne();
    }

    @Covers("107:AC-9")
    @Test
    void 구성원이_아닌_회원이_반려동물을_등록하면_리소스를_찾을_수_없다고_거절하고_반려동물이_남지_않는다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(() -> petService.registerPet(outsiderId, familyId, newPet()), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(petRepository.count()).isZero();
    }

    @Covers("107:AC-9")
    @Test
    void 삭제한_가족의_가족장이_반려동물_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        familyManager.delete(familyId, leaderId);

        assertRejected(() -> petService.findPets(leaderId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("108:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_정보를_수정하면_바뀐다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var pet = petService.updatePet(memberId, familyId, updatePet(petId, "나비"));

        assertThat(pet.getName().value()).isEqualTo("나비");
    }

    @Covers("108:AC-8")
    @Test
    void 구성원이_아닌_회원이_반려동물의_정보를_수정하면_리소스를_찾을_수_없다고_거절하고_바뀌지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(
            () -> petService.updatePet(outsiderId, familyId, updatePet(petId, "나비")),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(petRepository.findById(petId))
            .hasValueSatisfying(pet -> assertThat(pet.getName().value()).isEqualTo("보리"));
    }

    @Covers("108:AC-5")
    @Test
    void 가족장이_반려동물을_삭제하면_가족의_반려동물_목록에_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();

        petService.deletePet(leaderId, familyId, petId);

        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
    }

    @Covers({"108:AC-6", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_반려동물을_삭제하면_권한이_없다고_거절하고_삭제되지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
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
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();

        var sent = petService.sendPetToStar(leaderId, familyId, petId);

        assertThat(sent.getId()).isEqualTo(petId);
        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
        assertThat(petService.findStarPets(leaderId, familyId)).extracting(Pet::getId)
            .containsExactly(petId);
    }

    @Covers("109:AC-2")
    @Test
    void 가족장이_아닌_구성원도_별로_보낸_반려동물_목록을_본다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        petService.sendPetToStar(leaderId, familyId, petId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var starPets = petService.findStarPets(memberId, familyId);

        assertThat(starPets).extracting(Pet::getId)
            .containsExactly(petId);
    }

    @Covers("109:AC-3")
    @Test
    void 별로_보낸_반려동물이_없는_가족의_별로_보낸_반려동물_목록은_빈_목록이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        petService.registerPet(leaderId, familyId, newPet());

        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers("109:AC-9")
    @Test
    void 구성원이_아닌_회원이_별로_보낸_반려동물_목록을_요청하면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(() -> petService.findStarPets(outsiderId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"109:AC-5", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_반려동물을_별로_보내면_권한이_없다고_거절하고_가족의_반려동물_목록에_그대로_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(() -> petService.sendPetToStar(memberId, familyId, petId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(petService.findPets(leaderId, familyId)).hasSize(1);
        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers("109:AC-4")
    @Test
    void 가족장이_별로_보낸_반려동물을_되돌리면_가족의_반려동물_목록에_있고_별로_보낸_반려동물_목록에_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        petService.sendPetToStar(leaderId, familyId, petId);

        petService.bringPetBack(leaderId, familyId, petId);

        assertThat(petService.findPets(leaderId, familyId)).extracting(Pet::getId)
            .containsExactly(petId);
        assertThat(petService.findStarPets(leaderId, familyId)).isEmpty();
    }

    @Covers({"109:AC-5", "R-PET-7"})
    @Test
    void 가족장이_아닌_구성원이_별로_보낸_반려동물을_되돌리면_권한이_없다고_거절하고_별로_보낸_반려동물_목록에_그대로_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = petService.registerPet(leaderId, familyId, newPet()).getId();
        petService.sendPetToStar(leaderId, familyId, petId);
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(() -> petService.bringPetBack(memberId, familyId, petId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(petService.findStarPets(leaderId, familyId)).hasSize(1);
        assertThat(petService.findPets(leaderId, familyId)).isEmpty();
    }

    private UpdatePet updatePet(Long petId, String name) {
        return UpdatePet.of(petId, PetType.CAT, name, PetIcon.ICON_2);
    }

    private NewPet newPet() {
        return NewPet.of(PetType.DOG, "보리", PetIcon.ICON_1);
    }

}
