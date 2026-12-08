package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.junit.jupiter.api.Test;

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

}
