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

    @Test
    void 가족의_약_하나를_찾고_삭제했거나_다른_가족의_약이면_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var othersId = MedicineFixture.saveMedicine(medicineRepository, otherFamilyId).getId();
        var deleted = MedicineFixture.saveMedicine(medicineRepository, familyId);
        deleted.delete(false, LocalDateTime.now());
        medicineRepository.saveAndFlush(deleted);

        assertThat(medicineReader.findInFamily(familyId, medicineId).getId()).isEqualTo(medicineId);
        for (Long rejectedId : List.of(othersId, deleted.getId())) {
            assertRejected(() -> medicineReader.findInFamily(familyId, rejectedId), ErrorCode.DEFAULT_NOT_FOUND);
        }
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
