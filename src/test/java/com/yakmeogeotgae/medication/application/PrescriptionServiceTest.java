package com.yakmeogeotgae.medication.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.PrescriptionWithMedicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.implement.PetManager;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionServiceTest {

    private final PrescriptionService prescriptionService;

    private final PrescriptionRepository prescriptionRepository;

    private final MedicineRepository medicineRepository;

    private final PetRepository petRepository;

    private final FamilyManager familyManager;

    private final PetManager petManager;

    private final MemberRepository memberRepository;

    private final JdbcTemplate jdbcTemplate;

    @Covers({"123:AC-1", "124:AC-6"})
    @Test
    void 가족장이_아닌_구성원도_반려동물에게_가족의_약을_걸면_처방이_그_반려동물과_약을_가리키고_복용_시각이_함께_돌아온다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();

        var prescribed = prescriptionService.prescribe(memberId, familyId, petId, newPrescription(medicineId));

        assertThat(prescribed.prescription().getPetId()).isEqualTo(petId);
        assertThat(prescribed.prescription().getMedicineId()).isEqualTo(medicineId);
        assertThat(prescribed.medicine().getId()).isEqualTo(medicineId);
        assertThat(prescribed.doseTimes()).containsExactly(new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0")));
        assertThat(prescriptionRepository.count()).isOne();
    }

    @Covers("123:AC-12")
    @Test
    void 구성원이_아닌_회원이_처방을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();

        assertRejected(
            () -> prescriptionService.prescribe(outsiderId, familyId, petId, newPrescription(medicineId)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers("123:AC-13")
    @Test
    void 별로_보낸_반려동물에게_처방을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();

        assertRejected(
            () -> prescriptionService.prescribe(leaderId, familyId, inStarPetId, newPrescription(medicineId)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers({"123:AC-14", "R-MED-1"})
    @Test
    void 다른_가족의_약을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var othersMedicineId = MedicineFixture.saveMedicine(
            medicineRepository,
            FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId()).getId()
        )
            .getId();

        assertRejected(
            () -> prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(othersMedicineId)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers({"124:AC-6", "125:AC-1"})
    @Test
    void 가족장이_아닌_구성원도_처방을_수정하면_수정한_처방과_새_복용_시각이_돌아온다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = prescribe(leaderId, familyId, petId);

        var updated = prescriptionService.updatePrescription(
            memberId,
            familyId,
            petId,
            updatePrescription(prescriptionId)
        );

        assertThat(updated.prescription().getRepeatRule().repeatType()).isEqualTo(RepeatType.MONTHLY);
        assertThat(updated.medicine().getId()).isEqualTo(updated.prescription().getMedicineId());
        assertThat(updated.doseTimes()).containsExactly(new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5")));
    }

    @Covers("125:AC-12")
    @Test
    void 구성원이_아닌_회원이_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = prescribe(leaderId, familyId, petId);
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(
            () -> prescriptionService.updatePrescription(
                outsiderId,
                familyId,
                petId,
                updatePrescription(prescriptionId)
            ),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("125:AC-13")
    @Test
    void 별로_보낸_반려동물의_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = prescribe(leaderId, familyId, petId);
        petManager.sendToStar(familyId, petId);

        assertRejected(
            () -> prescriptionService.updatePrescription(
                leaderId,
                familyId,
                petId,
                updatePrescription(prescriptionId)
            ),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("125:AC-14")
    @Test
    void 다른_반려동물의_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var prescriptionId = prescribe(leaderId, familyId, PetFixture.savePet(petRepository, familyId, "보리").getId());
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();

        assertRejected(
            () -> prescriptionService.updatePrescription(
                leaderId,
                familyId,
                nabi,
                updatePrescription(prescriptionId)
            ),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("126:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_처방을_종료한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        prescriptionService.endPrescription(memberId, familyId, petId, prescriptionId);

        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    @Covers("126:AC-4")
    @Test
    void 구성원이_아닌_회원이_처방을_종료하면_리소스를_찾을_수_없다고_거절하고_처방은_진행_중이다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        assertRejected(
            () -> prescriptionService.endPrescription(outsiderId, familyId, petId, prescriptionId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("126:AC-5")
    @Test
    void 별로_보낸_반려동물의_처방을_종료하면_리소스를_찾을_수_없다고_거절하고_처방은_진행_중이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            inStarPetId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        )
            .getId();

        assertRejected(
            () -> prescriptionService.endPrescription(leaderId, familyId, inStarPetId, prescriptionId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("127:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_종료한_처방을_다시_활성화한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = saveEndedPrescription(familyId, petId);

        prescriptionService.reactivatePrescription(memberId, familyId, petId, prescriptionId);

        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("127:AC-7")
    @Test
    void 구성원이_아닌_회원이_처방을_다시_활성화하면_리소스를_찾을_수_없다고_거절하고_처방은_종료_상태다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = saveEndedPrescription(familyId, petId);

        assertRejected(
            () -> prescriptionService.reactivatePrescription(outsiderId, familyId, petId, prescriptionId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    @Covers({"127:AC-8", "R-PET-8"})
    @Test
    void 별로_보낸_반려동물의_처방을_다시_활성화하면_리소스를_찾을_수_없다고_거절하고_처방은_종료_상태다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();
        var prescriptionId = saveEndedPrescription(familyId, inStarPetId);

        assertRejected(
            () -> prescriptionService.reactivatePrescription(leaderId, familyId, inStarPetId, prescriptionId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    private Long saveEndedPrescription(Long familyId, Long petId) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        ).getId();
    }

    private void assertProgressStatus(Long prescriptionId, PrescriptionProgressStatus expected) {
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(expected);
    }

    @Covers("128:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_처방을_삭제하면_처방이_삭제_상태가_된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = prescribe(leaderId, familyId, petId);

        prescriptionService.deletePrescription(memberId, familyId, petId, prescriptionId);

        assertThat(prescriptionRepository.findById(prescriptionId))
            .hasValueSatisfying(prescription -> assertThat(prescription.isDeleted()).isTrue());
    }

    @Covers("128:AC-3")
    @Test
    void 구성원이_아닌_회원이_처방을_삭제하면_리소스를_찾을_수_없다고_거절하고_처방이_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = prescribe(leaderId, familyId, petId);

        assertRejected(
            () -> prescriptionService.deletePrescription(outsiderId, familyId, petId, prescriptionId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(prescriptionRepository.findById(prescriptionId))
            .hasValueSatisfying(prescription -> assertThat(prescription.isActive()).isTrue());
    }

    @Covers("124:AC-1")
    @Test
    void 가족장이_아닌_구성원도_처방_목록을_보면_진행_중인_처방과_종료한_처방이_각자의_약과_복용_시각을_가진다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var apoquel = saveMedicine(familyId, "아포퀠 5.4mg");
        var heart = saveMedicine(familyId, "심장약");
        var active = prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(apoquel))
            .prescription()
            .getId();
        var ended = prescriptionService
            .prescribe(leaderId, familyId, petId, newPrescription(heart, LocalTime.of(20, 0)))
            .prescription()
            .getId();
        prescriptionService.endPrescription(leaderId, familyId, petId, ended);

        var prescriptions = prescriptionService.findPrescriptions(memberId, familyId, petId);

        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        var evening = new DoseTime(LocalTime.of(20, 0), new BigDecimal("1.0"));
        assertThat(prescriptions)
            .extracting(
                prescriptionWithMedicine -> prescriptionWithMedicine.prescription().getId(),
                prescriptionWithMedicine -> prescriptionWithMedicine.prescription().getProgressStatus(),
                prescriptionWithMedicine -> prescriptionWithMedicine.medicine().getId(),
                PrescriptionWithMedicine::doseTimes
            )
            .containsExactlyInAnyOrder(
                tuple(active, PrescriptionProgressStatus.ACTIVE, apoquel, List.of(morning)),
                tuple(ended, PrescriptionProgressStatus.ENDED, heart, List.of(evening))
            );
    }

    @Covers("124:AC-7")
    @Test
    void 삭제한_약을_가리키는_처방이_남아_있어도_목록에_다른_처방과_함께_있고_수정된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var apoquel = saveMedicine(familyId, "아포퀠 5.4mg");
        var heart = saveMedicine(familyId, "심장약");
        prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(apoquel));
        var dangling = prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(heart))
            .prescription()
            .getId();
        deleteMedicine(heart);

        var prescriptions = prescriptionService.findPrescriptions(leaderId, familyId, petId);
        var updated = prescriptionService.updatePrescription(leaderId, familyId, petId, updatePrescription(dangling));

        assertThat(prescriptions).extracting(prescriptionWithMedicine -> prescriptionWithMedicine.medicine().getId())
            .containsExactlyInAnyOrder(apoquel, heart);
        assertThat(updated.medicine().getId()).isEqualTo(heart);
    }

    @Covers("124:AC-3")
    @Test
    void 처방을_건_적이_없는_반려동물의_처방_목록은_비어_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();

        var prescriptions = prescriptionService.findPrescriptions(leaderId, familyId, petId);

        assertThat(prescriptions).isEmpty();
    }

    @Covers("124:AC-4")
    @Test
    void 구성원이_아닌_회원이_처방_목록을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();

        assertRejected(
            () -> prescriptionService.findPrescriptions(outsiderId, familyId, petId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    @Covers("124:AC-5")
    @Test
    void 별로_보낸_반려동물의_처방_목록을_보면_리소스를_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();

        assertRejected(
            () -> prescriptionService.findPrescriptions(leaderId, familyId, inStarPetId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    /** 약의 삭제와 처방 걸기가 겹치면 남는 상태를 만든다. */
    private void deleteMedicine(Long medicineId) {
        var medicine = medicineRepository.findById(medicineId).orElseThrow();
        medicine.delete(false, LocalDateTime.now());
        medicineRepository.saveAndFlush(medicine);
    }

    private Long saveMedicine(Long familyId, String name) {
        return medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(name)
                .create()
        ).getId();
    }

    private Long prescribe(Long memberId, Long familyId, Long petId) {
        return prescriptionService
            .prescribe(
                memberId,
                familyId,
                petId,
                newPrescription(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            )
            .prescription()
            .getId();
    }

    private UpdatePrescription updatePrescription(Long prescriptionId) {
        return UpdatePrescription.of(
            prescriptionId,
            RepeatType.MONTHLY,
            null,
            null,
            15,
            null,
            List.of(NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("0.5"))),
            null
        );
    }

    private void assertUnchanged(Long prescriptionId) {
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY)
            );
    }

    private NewPrescription newPrescription(Long medicineId) {
        return newPrescription(medicineId, LocalTime.of(8, 0));
    }

    private NewPrescription newPrescription(Long medicineId, LocalTime doseTime) {
        return NewPrescription.of(
            medicineId,
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(NewDoseTime.of(doseTime, BigDecimal.ONE)),
            LocalDate.now().plusDays(1),
            null
        );
    }

}
