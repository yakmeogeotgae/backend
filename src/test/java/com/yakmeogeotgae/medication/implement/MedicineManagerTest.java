package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.dto.command.NewMedicine;
import com.yakmeogeotgae.medication.dto.command.UpdateMedicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class MedicineManagerTest {

    private final MedicineManager medicineManager;
    private final MedicineRepository medicineRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers({"121:AC-1", "121:AC-4", "R-MED-1"})
    @Test
    void 약을_등록하면_가족과_정리한_약_이름과_단위와_메모가_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        var registered = medicineManager.register(
            familyId,
            NewMedicine.of("  아포퀠   5.4mg ", DoseUnit.TABLET, "밥 먹고 먹이기")
        );

        assertThat(medicineRepository.findAll()).singleElement().satisfies(medicine -> {
            assertThat(medicine.getId()).isEqualTo(registered.getId());
            assertThat(medicine.getFamilyId()).isEqualTo(familyId);
            assertThat(medicine.getName().value()).isEqualTo("아포퀠 5.4mg");
            assertThat(medicine.getUnit()).isEqualTo(DoseUnit.TABLET);
            assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
        });
    }

    @Covers({"121:AC-8", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"Apoquel 5.4mg", "APOQUEL 5.4MG", "  Apoquel   5.4mg "})
    void 같은_가족에_같은_이름이나_대소문자만_다르거나_공백을_정리하면_같은_이름의_약이_있으면_거절하고_새로_남지_않는다(String name) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveMedicine(familyId, "Apoquel 5.4mg");

        assertThatThrownBy(() -> medicineManager.register(familyId, NewMedicine.of(name, DoseUnit.TABLET, null)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_NAME_DUPLICATED)
            );
        assertThat(medicineRepository.count()).isOne();
    }

    @Covers({"121:AC-9", "R-MED-1"})
    @Test
    void 다른_가족에_같은_이름의_약이_있어도_등록한다() {
        saveMedicine(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "아포퀠");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        medicineManager.register(familyId, NewMedicine.of("아포퀠", DoseUnit.TABLET, null));

        assertThat(medicineRepository.findAll()).extracting(Medicine::getFamilyId)
            .contains(familyId)
            .hasSize(2);
    }

    @Covers({"129:AC-6", "129:AC-1"})
    @Test
    void 약을_수정하면_정리한_약_이름과_단위와_메모가_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "아포퀠");
        savePrescription(familyId, saveMedicine(familyId, "처방한 약"));

        medicineManager.update(
            familyId,
            UpdateMedicine.of(medicineId, "  심장   약 ", DoseUnit.ML, "밥 먹고 먹이기")
        );

        assertThat(medicineRepository.findById(medicineId)).get().satisfies(medicine -> {
            assertThat(medicine.getName().value()).isEqualTo("심장 약");
            assertThat(medicine.getUnit()).isEqualTo(DoseUnit.ML);
            assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
        });
    }

    @Covers({"129:AC-8", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"Apoquel 5.4mg", "APOQUEL 5.4MG"})
    void 같은_가족의_다른_약과_같은_이름이나_대소문자만_다른_이름으로_수정하면_거절하고_바뀌지_않는다(String name) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveMedicine(familyId, "Apoquel 5.4mg");
        var medicineId = saveMedicine(familyId, "심장약");

        assertThatThrownBy(
            () -> medicineManager.update(familyId, UpdateMedicine.of(medicineId, name, DoseUnit.TABLET, null))
        ).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_NAME_DUPLICATED)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo("심장약");
    }

    @Covers({"129:AC-9", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"apoquel", "APOQUEL", "심장약"})
    void 지금의_이름이나_대소문자만_바꾼_이름이나_다른_가족의_약_이름으로는_수정한다(String name) {
        saveMedicine(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "심장약");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "apoquel");

        medicineManager.update(familyId, UpdateMedicine.of(medicineId, name, DoseUnit.TABLET, null));

        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo(name);
    }

    @Covers({"129:AC-4", "R-MED-3"})
    @Test
    void 처방한_적이_있는_약의_이름을_바꾸면_거절하고_바뀌지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        savePrescription(familyId, medicineId);

        assertThatThrownBy(
            () -> medicineManager.update(familyId, UpdateMedicine.of(medicineId, "신장약", DoseUnit.TABLET, null))
        ).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_ALREADY_PRESCRIBED)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo("심장약");
    }

    @Covers({"129:AC-3", "R-MED-3"})
    @Test
    void 처방한_적이_있는_약은_이름에_앞뒤_공백을_더해_보내도_메모를_고친다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        savePrescription(familyId, medicineId);

        medicineManager.update(familyId, UpdateMedicine.of(medicineId, "  심장약  ", DoseUnit.TABLET, "밥 먹고 먹이기"));

        assertThat(medicineRepository.findById(medicineId)).get().satisfies(medicine -> {
            assertThat(medicine.getName().value()).isEqualTo("심장약");
            assertThat(medicine.getUnit()).isEqualTo(DoseUnit.TABLET);
            assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
        });
    }

    @Covers("129:AC-5")
    @Test
    void 삭제한_처방만_있는_약은_이름과_단위를_수정한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        var prescription = savePrescription(familyId, medicineId);
        prescription.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(prescription);

        medicineManager.update(familyId, UpdateMedicine.of(medicineId, "신장약", DoseUnit.ML, null));

        assertThat(medicineRepository.findById(medicineId)).get().satisfies(medicine -> {
            assertThat(medicine.getName().value()).isEqualTo("신장약");
            assertThat(medicine.getUnit()).isEqualTo(DoseUnit.ML);
        });
    }

    @Covers("129:AC-10")
    @Test
    void 다른_가족의_약은_수정하지_못하고_바뀌지_않는다() {
        var medicineId = saveMedicine(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "심장약");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertThatThrownBy(
            () -> medicineManager.update(familyId, UpdateMedicine.of(medicineId, "신장약", DoseUnit.TABLET, null))
        ).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(medicine -> medicine.getName().value())
            .isEqualTo("심장약");
    }

    @Covers({"130:AC-1", "R-MED-3"})
    @Test
    void 처방한_적이_없는_약을_삭제하면_삭제_상태로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        savePrescription(familyId, saveMedicine(familyId, "처방한 약"));

        medicineManager.delete(familyId, medicineId);

        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(true);
    }

    @Covers("130:AC-2")
    @Test
    void 삭제한_처방만_있는_약은_삭제한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        var prescription = savePrescription(familyId, medicineId);
        prescription.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(prescription);

        medicineManager.delete(familyId, medicineId);

        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(true);
    }

    @Covers({"130:AC-3", "R-MED-3"})
    @Test
    void 처방한_적이_있는_약을_삭제하면_거절하고_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = saveMedicine(familyId, "심장약");
        savePrescription(familyId, medicineId);

        assertThatThrownBy(() -> medicineManager.delete(familyId, medicineId)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_ALREADY_PRESCRIBED)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(false);
    }

    @Covers("130:AC-6")
    @Test
    void 다른_가족의_약은_삭제하지_못하고_삭제되지_않는다() {
        var medicineId = saveMedicine(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "심장약");
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertThatThrownBy(() -> medicineManager.delete(familyId, medicineId)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
        assertThat(medicineRepository.findById(medicineId)).get()
            .extracting(Medicine::isDeleted)
            .isEqualTo(false);
    }

    @Covers("130:AC-7")
    @Test
    void 삭제한_약과_같은_이름으로_다시_등록한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        medicineManager.delete(familyId, saveMedicine(familyId, "심장약"));

        var registered = medicineManager.register(familyId, NewMedicine.of("심장약", DoseUnit.TABLET, null));

        assertThat(registered.getName().value()).isEqualTo("심장약");
    }

    private Prescription savePrescription(Long familyId, Long medicineId) {
        Long petId = PetFixture.savePet(petRepository, familyId).getId();

        return PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId);
    }

    private Long saveMedicine(Long familyId, String name) {
        return medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(name)
                .create()
        ).getId();
    }

}
