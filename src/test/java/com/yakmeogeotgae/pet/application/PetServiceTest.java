package com.yakmeogeotgae.pet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.application.dto.NewPet;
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
