package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.pet.domain.Pet;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** {@code record}는 먼저 남긴 기록이고, 기록이 없으면 null이다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseToNudge(
    Long doseId,
    Long familyId,
    LocalDateTime scheduledAt,
    String petName,
    boolean prescriptionEnded,
    @Nullable
    DoseRecordSummary record
) {

    public static DoseToNudge of(Dose dose, Pet pet, Prescription prescription, @Nullable DoseRecordSummary record) {
        return DoseToNudge.builder()
            .doseId(dose.getId())
            .familyId(pet.getFamilyId())
            .scheduledAt(dose.getScheduledAt())
            .petName(pet.getName().value())
            .prescriptionEnded(!prescription.isInProgress())
            .record(record)
            .build();
    }

    /** 비동기 작업이 실패하면 인자가 로그에 남아, 사용자가 쓴 이름과 기록을 뺀다. */
    @Override
    public String toString() {
        return "DoseToNudge[doseId=%d, familyId=%d, scheduledAt=%s]".formatted(doseId, familyId, scheduledAt);
    }

}
