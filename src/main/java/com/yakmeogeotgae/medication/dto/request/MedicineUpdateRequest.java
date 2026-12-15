package com.yakmeogeotgae.medication.dto.request;

import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.dto.command.UpdateMedicine;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record MedicineUpdateRequest(
    @NotNull(message = "name은 필수입니다.")
    @Schema(description = "약 이름. 숫자와 기호를 쓸 수 있고, 공백을 정리한 뒤 1자 이상 30자 이하다. 줄바꿈 같은 제어 문자는 쓸 수 없다", example = "심장약")
    String name,

    @NotNull(message = "unit은 필수입니다.")
    @Schema(description = "용량 단위. TABLET(정), ML(ml), MG(mg), PACKET(포), CAPSULE(캡슐), DROP(방울), PIECE(개), SPOON(스푼), TIMES(회) 중 하나다", example = "TABLET")
    DoseUnit unit,

    @Schema(description = "메모. 선택이고 200자 이하다. 없거나 `null`이면 메모를 지운다", example = "밥 먹고 먹이기")
    String memo
) {

    public UpdateMedicine toUpdateMedicine(Long medicineId) {
        return UpdateMedicine.of(medicineId, name, unit, memo);
    }

}
