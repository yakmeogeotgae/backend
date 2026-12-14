package com.yakmeogeotgae.medication.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.medication.application.dto.DoseDetail;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.medication.input.FindDose;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class DoseServiceTest {

    private final DoseService doseService;

    private final DoseRepository doseRepository;

    private final PrescriptionRepository prescriptionRepository;

    private final MedicineRepository medicineRepository;

    private final PetRepository petRepository;

    private final FamilyManager familyManager;

    private final MemberRepository memberRepository;

    private final JdbcTemplate jdbcTemplate;

    @Covers({"163:AC-1", "163:AC-5", "R-MED-12"})
    @Test
    void 가족장이_아닌_구성원도_날짜_없이_보면_함께_있는_반려동물마다_오늘의_복용이_예정_시각이_이른_것부터_반려동물과_약과_상태를_가진다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var borisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, bori, apoquel).getId();
        var nabisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, apoquel).getId();
        var today = LocalDate.now();
        var borisDose = DoseFixture.saveDose(doseRepository, borisPrescription, today.atTime(23, 59)).getId();
        var nabisDose = DoseFixture.saveDose(doseRepository, nabisPrescription, today.atTime(23, 58)).getId();

        var doses = doseService.findDoses(memberId, familyId, FindDose.of(null, null));

        assertThat(doses)
            .extracting(
                detail -> detail.dose().getId(),
                detail -> detail.pet().getId(),
                detail -> detail.prescription().getId(),
                detail -> detail.medicine().getId(),
                DoseDetail::progressStatus
            )
            .containsExactly(
                tuple(nabisDose, nabi, nabisPrescription, apoquel, DoseProgressStatus.PENDING),
                tuple(borisDose, bori, borisPrescription, apoquel, DoseProgressStatus.PENDING)
            );
    }

    @Covers({"163:AC-2", "163:AC-4"})
    @Test
    void 지난_날짜를_고르면_그날의_복용만_지금_시각의_상태로_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        var yesterday = LocalDate.now().minusDays(1);
        var yesterdays = DoseFixture.saveDose(doseRepository, prescriptionId, yesterday.atTime(8, 0)).getId();
        DoseFixture.saveDose(doseRepository, prescriptionId, yesterday.plusDays(1).atTime(23, 59));

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, yesterday));

        assertThat(doses).extracting(detail -> detail.dose().getId(), DoseDetail::progressStatus)
            .containsExactly(tuple(yesterdays, DoseProgressStatus.MISSED));
    }

    @Covers({"163:AC-6", "163:AC-8"})
    @Test
    void 별로_보낸_반려동물을_고르면_그_반려동물의_그날_복용만_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
                .create()
        ).getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var borisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, bori, apoquel).getId();
        var nabisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, apoquel).getId();
        var yesterday = LocalDate.now().minusDays(1);
        DoseFixture.saveDose(doseRepository, borisPrescription, yesterday.atTime(8, 0));
        var nabisDose = DoseFixture.saveDose(doseRepository, nabisPrescription, yesterday.atTime(8, 0)).getId();

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(nabi, yesterday));

        assertThat(doses).extracting(detail -> detail.dose().getId(), detail -> detail.pet().getId())
            .containsExactly(tuple(nabisDose, nabi));
    }

    @Covers("163:AC-11")
    @Test
    void 앞날을_고르면_빈_목록이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        var today = LocalDate.now();
        DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(23, 59));

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, today.plusDays(1)));

        assertThat(doses).isEmpty();
    }

    @Covers("163:AC-11")
    @Test
    void 반려동물이_없는_가족은_빈_목록이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, null));

        assertThat(doses).isEmpty();
    }

    @Covers("163:AC-13")
    @Test
    void 구성원이_아닌_회원이_복용_목록을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        PetFixture.savePet(petRepository, familyId);

        assertRejected(
            () -> doseService.findDoses(outsiderId, familyId, FindDose.of(null, null)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

}
