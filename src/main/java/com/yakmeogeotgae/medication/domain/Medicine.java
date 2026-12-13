package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 가족의 약 목록에 있는 약. 가족은 연관관계 없이 ID로만 가리킨다(R-MED-1). */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Medicine extends BaseEntity {

    private static final int MEMO_MAX_LENGTH = 200;

    @Column(nullable = false)
    private Long familyId;

    @Embedded
    private MedicineName name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DoseUnit unit;

    @Column(length = MEMO_MAX_LENGTH)
    private String memo;

    /** 약을 가족의 약 목록에 등록한다. 메모는 선택이고 200자 이하다(R-MED-18). */
    public static Medicine register(Long familyId, MedicineName name, DoseUnit unit, String memo) {
        validateMemo(memo);

        Medicine medicine = new Medicine();

        medicine.familyId = requireNonNull(familyId, "familyId");
        medicine.name = requireNonNull(name, "name");
        medicine.unit = requireNonNull(unit, "unit");
        medicine.memo = memo;

        return medicine;
    }

    /**
     * 약의 이름, 단위, 메모를 고친다. 메모를 주지 않으면 지운다. 처방한 적이 있는 약은 이름과 단위를 바꾸지 않는다(R-MED-3). 영문 대소문자만 바꾸는 것도 바꾸는 것이다.
     */
    public void update(MedicineName name, DoseUnit unit, String memo, boolean prescribed) {
        requireNonNull(name, "name");
        requireNonNull(unit, "unit");
        validateUpdate(name, unit, memo, prescribed);

        this.name = name;
        this.unit = unit;
        this.memo = memo;
    }

    private void validateUpdate(MedicineName newName, DoseUnit newUnit, String newMemo, boolean prescribed) {
        validateMemo(newMemo);

        if (prescribed && (!name.equals(newName) || unit != newUnit)) {
            throw new CustomException(ErrorCode.MEDICINE_ALREADY_PRESCRIBED);
        }
    }

    /** 약을 삭제한다. 처방한 적이 있는 약은 삭제하지 않는다(R-MED-3). */
    public void delete(boolean prescribed, LocalDateTime now) {
        if (prescribed) {
            throw new CustomException(ErrorCode.MEDICINE_ALREADY_PRESCRIBED);
        }

        delete(now);
    }

    private static void validateMemo(String memo) {
        if (memo != null && memo.codePointCount(0, memo.length()) > MEMO_MAX_LENGTH) {
            throw CustomException.validation("memo", "메모는 200자 이하여야 합니다.");
        }
    }

}
