package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseMark;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record DailyDoseMark(
    @Schema(description = "날짜", example = "2026-12-01")
    LocalDate date,

    @Schema(description = "그날의 표시. 놓침이 하나라도 있으면 MISSED, 모두 먹였거나 건너뛰었으면 COMPLETED다", example = "COMPLETED")
    DoseMark mark
) {

    /** 표시가 있는 날만 날짜가 이른 것부터 있다. 기록은 복용 id로 찾는다. */
    public static List<DailyDoseMark> of(List<Dose> doses, Map<Long, DoseRecordType> recordTypes, LocalDateTime now) {
        Map<LocalDate, List<DoseProgressStatus>> statusesByDate = doses.stream()
            .collect(
                Collectors.groupingBy(
                    dose -> dose.getScheduledAt().toLocalDate(),
                    TreeMap::new,
                    Collectors.mapping(
                        dose -> dose.progressStatusAt(now, recordTypes.get(dose.getId())),
                        Collectors.toList()
                    )
                )
            );

        return statusesByDate.entrySet()
            .stream()
            .flatMap(
                entry -> DoseMark.from(entry.getValue())
                    .map(
                        mark -> DailyDoseMark.builder()
                            .date(entry.getKey())
                            .mark(mark)
                            .build()
                    )
                    .stream()
            )
            .toList();
    }

}
