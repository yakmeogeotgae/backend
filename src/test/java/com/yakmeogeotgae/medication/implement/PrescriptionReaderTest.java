package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionReaderTest {

    private final PrescriptionReader prescriptionReader;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Test
    void 반려동물의_처방을_찾으면_삭제하지_않은_처방마다_자신의_약과_삭제하지_않은_복용_시각이_이른_시각부터_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var heart = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori, apoquel).getId();
        var ended = saveEnded(bori, heart);
        saveDeleted(
            PrescriptionFixture.prescription()
                .petId(bori)
                .medicineId(apoquel)
        );
        PrescriptionFixture.savePrescription(prescriptionRepository, nabi, apoquel);
        var evening = new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"));
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        var noon = new DoseTime(LocalTime.of(12, 0), new BigDecimal("2.0"));
        var removed = PrescriptionDoseTime.create(active, noon);
        removed.delete(LocalDateTime.now());
        prescriptionDoseTimeRepository.saveAllAndFlush(
            List.of(
                PrescriptionDoseTime.create(active, evening),
                PrescriptionDoseTime.create(ended, noon),
                PrescriptionDoseTime.create(active, morning),
                removed
            )
        );

        var details = prescriptionReader.findDetailsByPet(bori);

        assertThat(details)
            .extracting(
                detail -> detail.prescription().getId(),
                detail -> detail.medicine().getId(),
                PrescriptionDetail::doseTimes
            )
            .containsExactlyInAnyOrder(
                tuple(active, apoquel, List.of(morning, evening)),
                tuple(ended, heart, List.of(noon))
            );
    }

    @Test
    void 반려동물의_진행_중인_처방만_찾고_종료했거나_삭제했거나_다른_반려동물의_처방이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicineId).getId();
        var ended = saveEnded(bori, medicineId);
        var deleted = saveDeleted(
            PrescriptionFixture.prescription()
                .petId(bori)
                .medicineId(medicineId)
        );
        var nabis = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, medicineId).getId();

        assertThat(prescriptionReader.findActive(bori, active).getId()).isEqualTo(active);
        for (Long prescriptionId : List.of(ended, deleted, nabis)) {
            assertRejected(() -> prescriptionReader.findActive(bori, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    @Test
    void 반려동물의_처방_하나를_찾고_삭제했거나_다른_반려동물의_처방이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicineId).getId();
        var deleted = saveDeleted(
            PrescriptionFixture.prescription()
                .petId(bori)
                .medicineId(medicineId)
        );
        var nabis = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, medicineId).getId();

        assertThat(prescriptionReader.findOfPet(bori, active).getId()).isEqualTo(active);
        for (Long prescriptionId : List.of(deleted, nabis)) {
            assertRejected(() -> prescriptionReader.findOfPet(bori, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    @Test
    void 반려동물의_종료한_처방만_찾고_진행_중이거나_삭제했거나_다른_반려동물의_처방이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicineId).getId();
        var ended = saveEnded(bori, medicineId);
        var deleted = saveDeleted(
            PrescriptionFixture.prescription()
                .petId(bori)
                .medicineId(medicineId)
                .ended()
        );
        var nabis = saveEnded(nabi, medicineId);

        assertThat(prescriptionReader.findEnded(bori, ended).getId()).isEqualTo(ended);
        for (Long prescriptionId : List.of(active, deleted, nabis)) {
            assertRejected(() -> prescriptionReader.findEnded(bori, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    private Long saveEnded(Long petId, Long medicineId) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
    }

    private Long saveDeleted(PrescriptionFixture fixture) {
        var prescription = fixture.create();
        prescription.delete(LocalDateTime.now());

        return prescriptionRepository.saveAndFlush(prescription).getId();
    }

}
