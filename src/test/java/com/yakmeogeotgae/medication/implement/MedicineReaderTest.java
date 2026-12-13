package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class MedicineReaderTest {

    private final MedicineReader medicineReader;
    private final MedicineRepository medicineRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("123:AC-14")
    @Test
    void 가족의_약_하나를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);

        var found = medicineReader.findInFamily(familyId, medicine.getId());

        assertThat(found.getId()).isEqualTo(medicine.getId());
    }

    @Covers({"123:AC-14", "130:AC-6"})
    @Test
    void 없는_약을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        assertRejected(() -> medicineReader.findInFamily(familyId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"123:AC-14", "130:AC-6"})
    @Test
    void 다른_가족의_약을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var others = MedicineFixture
            .saveMedicine(medicineRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId());

        assertRejected(() -> medicineReader.findInFamily(familyId, others.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("130:AC-6")
    @Test
    void 삭제한_약을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        medicine.delete(false, LocalDateTime.now());
        medicineRepository.saveAndFlush(medicine);

        assertRejected(() -> medicineReader.findInFamily(familyId, medicine.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("124:AC-7")
    @Test
    void 처방의_약을_찾으면_삭제한_약도_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var deleted = MedicineFixture.saveMedicine(medicineRepository, familyId);
        deleted.delete(false, LocalDateTime.now());
        medicineRepository.saveAndFlush(deleted);
        var heart = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name("심장약")
                .create()
        );

        var one = medicineReader.findPrescribed(deleted.getId());
        var all = medicineReader.findPrescribed(List.of(deleted.getId(), heart.getId()));

        assertThat(one.getId()).isEqualTo(deleted.getId());
        assertThat(all).extracting(Medicine::getId)
            .containsExactlyInAnyOrder(deleted.getId(), heart.getId());
    }

    @Covers({"122:AC-1", "R-MED-1"})
    @Test
    void 가족의_약_목록을_찾으면_그_가족의_삭제하지_않은_약만_모두_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var deleted = MedicineFixture.saveMedicine(medicineRepository, familyId);
        deleted.delete(false, LocalDateTime.now());
        medicineRepository.saveAndFlush(deleted);
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var heart = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name("심장약")
                .create()
        );
        MedicineFixture
            .saveMedicine(medicineRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId());

        var found = medicineReader.findByFamily(familyId);

        assertThat(found).extracting(Medicine::getId)
            .containsExactlyInAnyOrder(apoquel.getId(), heart.getId());
    }

}
