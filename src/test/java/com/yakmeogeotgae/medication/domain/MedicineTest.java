package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MedicineTest {

    @Covers({"121:AC-1", "R-MED-1", "R-MED-4"})
    @Test
    void 약을_등록하면_받은_가족과_약_이름과_단위와_메모를_가진다() {
        var name = new MedicineName("아포퀠 5.4mg");

        var medicine = Medicine.register(3L, name, DoseUnit.TABLET, "밥 먹고 먹이기");

        assertThat(medicine.getFamilyId()).isEqualTo(3L);
        assertThat(medicine.getName()).isEqualTo(name);
        assertThat(medicine.getUnit()).isEqualTo(DoseUnit.TABLET);
        assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
    }

    @Covers("121:AC-2")
    @Test
    void 메모_없이_약을_등록하면_메모가_없다() {
        var medicine = Medicine.register(3L, new MedicineName("아포퀠"), DoseUnit.TABLET, null);

        assertThat(medicine.getMemo()).isNull();
    }

    @Covers({"121:AC-6", "R-MED-18"})
    @Test
    void 메모가_200자이면_받는다() {
        var memo = "가".repeat(200);

        var medicine = Medicine.register(3L, new MedicineName("아포퀠"), DoseUnit.TABLET, memo);

        assertThat(medicine.getMemo()).isEqualTo(memo);
    }

    @Covers({"121:AC-6", "R-MED-18"})
    @Test
    void 메모가_201자이면_거절한다() {
        var memo = "가".repeat(201);

        assertThatThrownBy(() -> Medicine.register(3L, new MedicineName("아포퀠"), DoseUnit.TABLET, memo))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("memo");
                assertThat(e.getErrors().getFirst().reason()).isNotBlank();
            });
    }

    @Covers({"129:AC-1", "129:AC-2", "R-MED-3"})
    @Test
    void 처방한_적이_없는_약을_수정하면_이름과_단위와_메모가_바뀌고_메모를_주지_않으면_지워진다() {
        var medicine = MedicineFixture.medicine()
            .memo("밥 먹고 먹이기")
            .create();
        var name = new MedicineName("심장약");

        medicine.update(name, DoseUnit.ML, null, false);

        assertThat(medicine.getName()).isEqualTo(name);
        assertThat(medicine.getUnit()).isEqualTo(DoseUnit.ML);
        assertThat(medicine.getMemo()).isNull();
    }

    @Covers({"129:AC-3", "R-MED-3"})
    @Test
    void 처방한_적이_있는_약은_이름과_단위가_그대로면_메모를_고친다() {
        var medicine = MedicineFixture.medicine()
            .name("심장약")
            .unit(DoseUnit.TABLET)
            .create();

        medicine.update(new MedicineName("심장약"), DoseUnit.TABLET, "밥 먹고 먹이기", true);

        assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
    }

    @Covers({"129:AC-4", "R-MED-3"})
    @ParameterizedTest
    @CsvSource({"다른 약, TABLET", "Apoquel, TABLET", "apoquel, ML"})
    void 처방한_적이_있는_약의_이름이나_단위를_바꾸면_거절하고_아무것도_바뀌지_않는다(String newName, DoseUnit newUnit) {
        var medicine = MedicineFixture.medicine()
            .name("apoquel")
            .unit(DoseUnit.TABLET)
            .memo("밥 먹고 먹이기")
            .create();

        assertThatThrownBy(() -> medicine.update(new MedicineName(newName), newUnit, "새 메모", true))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_ALREADY_PRESCRIBED)
            );
        assertThat(medicine.getName().value()).isEqualTo("apoquel");
        assertThat(medicine.getUnit()).isEqualTo(DoseUnit.TABLET);
        assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
    }

    @Covers({"129:AC-7", "R-MED-18"})
    @Test
    void 수정하는_메모가_201자이면_거절한다() {
        var medicine = MedicineFixture.medicine()
            .name("심장약")
            .memo("밥 먹고 먹이기")
            .create();
        var memo = "가".repeat(201);

        assertThatThrownBy(() -> medicine.update(new MedicineName("신장약"), medicine.getUnit(), memo, false))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("memo")
            );
        assertThat(medicine.getName().value()).isEqualTo("심장약");
        assertThat(medicine.getMemo()).isEqualTo("밥 먹고 먹이기");
    }

    @Covers({"130:AC-1", "R-MED-3"})
    @Test
    void 처방한_적이_없는_약을_삭제하면_삭제_상태가_된다() {
        var medicine = MedicineFixture.medicine().create();
        var now = LocalDateTime.of(2026, 12, 13, 9, 0);

        medicine.delete(false, now);

        assertThat(medicine.isDeleted()).isTrue();
        assertThat(medicine.getDeletedAt()).isEqualTo(now);
    }

    @Covers({"130:AC-3", "R-MED-3"})
    @Test
    void 처방한_적이_있는_약을_삭제하면_거절하고_삭제되지_않는다() {
        var medicine = MedicineFixture.medicine().create();

        assertThatThrownBy(() -> medicine.delete(true, LocalDateTime.of(2026, 12, 13, 9, 0)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEDICINE_ALREADY_PRESCRIBED)
            );
        assertThat(medicine.isDeleted()).isFalse();
    }

}
