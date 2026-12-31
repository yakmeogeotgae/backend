package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한 복용에 삭제되지 않은 기록은 하나다. DB에서는 마이그레이션의 부분 유일 인덱스가 지킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class DoseRecord extends BaseEntity {

    @Column(nullable = false)
    private Long doseId;

    @Column(nullable = false)
    private Long recorderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DoseRecordType type;

    @Column(nullable = false)
    private LocalDateTime recordedAt;

    @Column(length = 200)
    private String reason;

    static DoseRecord record(
        Long doseId,
        Long recorderId,
        DoseRecordType type,
        String reason,
        LocalDateTime recordedAt
    ) {
        validateReason(reason);

        DoseRecord doseRecord = new DoseRecord();

        doseRecord.doseId = requireNonNull(doseId, "doseId");
        doseRecord.recorderId = requireNonNull(recorderId, "recorderId");
        doseRecord.type = requireNonNull(type, "type");
        doseRecord.recordedAt = requireNonNull(recordedAt, "recordedAt");
        doseRecord.reason = reason;

        return doseRecord;
    }

    public boolean isGiven() {
        return type == DoseRecordType.GIVEN;
    }

    void cancel(Long memberId, LocalDateTime now) {
        if (!recorderId.equals(memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_FORBIDDEN);
        }

        delete(now);
    }

    private static void validateReason(String reason) {
        if (reason != null && reason.codePointCount(0, reason.length()) > 200) {
            throw CustomException.validation("reason", "사유는 200자 이하여야 합니다.");
        }
    }

}
