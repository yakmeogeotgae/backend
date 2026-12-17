package com.yakmeogeotgae.medication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.dto.command.NewMedicine;
import com.yakmeogeotgae.medication.dto.command.UpdateMedicine;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class MedicineServiceTest {

    private final MedicineService medicineService;
    private final MedicineRepository medicineRepository;
    private final FamilyManager familyManager;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("121:AC-1")
    @Test
    void 가족장이_아닌_구성원도_약을_등록하면_그_가족의_약이_된다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        var medicine = medicineService.registerMedicine(memberId, familyId, newMedicine());

        assertThat(medicine.getFamilyId()).isEqualTo(familyId);
        assertThat(medicineRepository.count()).isOne();
    }

    @Covers("121:AC-10")
    @Test
    void 구성원이_아닌_회원이_약을_등록하면_리소스를_찾을_수_없다고_거절하고_약이_남지_않는다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(() -> medicineService.registerMedicine(outsiderId, familyId, newMedicine()))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(medicineRepository.count()).isZero();
    }

    @Test
    void 가족장이_아닌_구성원도_약_목록을_본다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var medicineId = medicineService.registerMedicine(leaderId, familyId, newMedicine()).getId();

        var medicines = medicineService.findMedicines(memberId, familyId);

        assertThat(medicines).extracting(Medicine::getId)
            .containsExactly(medicineId);
    }

    @Covers("122:AC-3")
    @Test
    void 구성원이_아닌_회원이_약_목록을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(() -> medicineService.findMedicines(outsiderId, familyId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    @Covers("129:AC-1")
    @Test
    void 가족장이_아닌_구성원도_약을_수정하면_약이_바뀐다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var medicineId = medicineService.registerMedicine(leaderId, familyId, newMedicine()).getId();

        medicineService.updateMedicine(memberId, familyId, updateMedicine(medicineId));

        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo("심장약");
    }

    @Covers("129:AC-10")
    @Test
    void 구성원이_아닌_회원이_약을_수정하면_리소스를_찾을_수_없다고_거절하고_약이_바뀌지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var medicineId = medicineService.registerMedicine(leaderId, familyId, newMedicine()).getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(
            () -> medicineService.updateMedicine(outsiderId, familyId, updateMedicine(medicineId))
        ).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo("아포퀠 5.4mg");
    }

    @Test
    void 가족장이_약을_삭제하면_약이_삭제된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var medicineId = medicineService.registerMedicine(leaderId, familyId, newMedicine()).getId();

        medicineService.deleteMedicine(leaderId, familyId, medicineId);

        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(true);
    }

    @Covers({"130:AC-4", "R-MED-17"})
    @Test
    void 가족장이_아닌_구성원이_약을_삭제하면_권한이_없다고_거절하고_약이_삭제되지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var medicineId = medicineService.registerMedicine(leaderId, familyId, newMedicine()).getId();

        assertThatThrownBy(() -> medicineService.deleteMedicine(memberId, familyId, medicineId)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_FORBIDDEN)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(false);
    }

    private UpdateMedicine updateMedicine(Long medicineId) {
        return UpdateMedicine.of(medicineId, "심장약", DoseUnit.TABLET, null);
    }

    private NewMedicine newMedicine() {
        return NewMedicine.of("아포퀠 5.4mg", DoseUnit.TABLET, null);
    }

}
