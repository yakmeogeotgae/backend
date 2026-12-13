package com.yakmeogeotgae.medication.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * 처방에서 정한, 하루 중 먹이는 시각과 그 시각의 양(R-MED-4). 양의 단위는 약의 단위다. 양은 0보다 크고 소수 첫째 자리까지이며 999.9 이하다. 소수 첫째 자리와
 * 상한은 티켓 담당자의 결정이다(#123).
 */
@Embeddable
public record DoseTime(
    @Column(name = "dose_time", nullable = false)
    LocalTime time,

    @Column(nullable = false, precision = 4, scale = DoseTime.AMOUNT_SCALE)
    BigDecimal amount
) {

    static final int AMOUNT_SCALE = 1;

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999.9");

    public DoseTime {
        if (time == null) {
            throw CustomException.validation("time", "복용 시각은 비어 있을 수 없습니다.");
        }
        if (amount == null
            || amount.signum() <= 0
            || amount.stripTrailingZeros().scale() > AMOUNT_SCALE
            || amount.compareTo(MAX_AMOUNT) > 0) {
            throw CustomException.validation("amount", "양은 0보다 크고 999.9 이하이며 소수 첫째 자리까지여야 합니다.");
        }

        amount = amount.setScale(AMOUNT_SCALE);
    }

}
