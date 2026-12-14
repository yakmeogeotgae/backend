package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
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

    static DoseRecord of(Long doseId, Long recorderId, DoseRecordType type, LocalDateTime recordedAt) {
        DoseRecord doseRecord = new DoseRecord();

        doseRecord.doseId = requireNonNull(doseId, "doseId");
        doseRecord.recorderId = requireNonNull(recorderId, "recorderId");
        doseRecord.type = requireNonNull(type, "type");
        doseRecord.recordedAt = requireNonNull(recordedAt, "recordedAt");

        return doseRecord;
    }

}
