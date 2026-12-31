package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.pet.domain.Pet;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

/** {@code unit}은 사람이 읽는 표기다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseToRemind(
    Long doseId,
    Long familyId,
    LocalDateTime scheduledAt,
    DoseProgressStatus progressStatus,
    String petName,
    String medicineName,
    BigDecimal amount,
    String unit
) {

    /** 기록이 없는 복용만 받는다. */
    public static DoseToRemind of(Dose dose, Pet pet, Medicine medicine, LocalDateTime now) {
        return DoseToRemind.builder()
            .doseId(dose.getId())
            .familyId(pet.getFamilyId())
            .scheduledAt(dose.getScheduledAt())
            .progressStatus(dose.progressStatusAt(now, null))
            .petName(pet.getName().value())
            .medicineName(medicine.getName().value())
            .amount(dose.getAmount())
            .unit(medicine.getUnit().getLabel())
            .build();
    }

    /** 비동기 작업이 실패하면 인자가 로그에 남아, 사용자가 쓴 이름을 뺀다. */
    @Override
    public String toString() {
        return "DoseToRemind[doseId=%d, familyId=%d, scheduledAt=%s]".formatted(doseId, familyId, scheduledAt);
    }

}
