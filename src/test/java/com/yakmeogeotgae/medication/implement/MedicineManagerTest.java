package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.input.NewMedicine;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class MedicineManagerTest {

    private final MedicineManager medicineManager;
    private final MedicineRepository medicineRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers({"121:AC-1", "121:AC-4", "R-MED-1"})
    @Test
    void 약을_등록하면_가족과_정리한_약_이름과_단위와_메모가_남는다() {
        var familyId = saveFamily();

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
        var familyId = saveFamily();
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
        saveMedicine(saveFamily(), "아포퀠");
        var familyId = saveFamily();

        medicineManager.register(familyId, NewMedicine.of("아포퀠", DoseUnit.TABLET, null));

        assertThat(medicineRepository.findAll()).extracting(Medicine::getFamilyId)
            .contains(familyId)
            .hasSize(2);
    }

    private void saveMedicine(Long familyId, String name) {
        medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(name)
                .create()
        );
    }

    private Long saveFamily() {
        Long leaderId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
