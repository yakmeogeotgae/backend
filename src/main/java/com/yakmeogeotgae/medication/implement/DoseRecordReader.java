package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseRecordReader {

    private final DoseRecordRepository doseRecordRepository;
    private final MemberReader memberReader;

    public DoseRecord find(Long doseId) {
        return doseRecordRepository.findByDoseIdAndStatus(doseId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public Optional<DoseRecord> findPrevious(Long doseId) {
        return doseRecordRepository.findByDoseIdAndStatus(doseId, EntityStatus.ACTIVE);
    }

    public DoseRecordSummary findSummary(DoseRecord doseRecord) {
        Member recorder = memberReader.findIncludingWithdrawn(List.of(doseRecord.getRecorderId()))
            .getFirst();

        return DoseRecordSummary.of(doseRecord, recorder);
    }

    /** 기록이 없는 복용은 결과에 없다. */
    public Map<Long, DoseRecordSummary> findSummaries(List<Dose> doses) {
        List<DoseRecord> records = findAllOf(doses);
        List<Long> recorderIds = records.stream()
            .map(DoseRecord::getRecorderId)
            .distinct()
            .toList();
        Map<Long, Member> recorders = memberReader.findIncludingWithdrawn(recorderIds)
            .stream()
            .collect(Collectors.toMap(Member::getId, Function.identity()));

        return records.stream()
            .collect(
                Collectors.toMap(
                    DoseRecord::getDoseId,
                    record -> DoseRecordSummary.of(record, recorders.get(record.getRecorderId()))
                )
            );
    }

    /** 누른 사람이 필요 없을 때 쓴다. 기록이 없는 복용은 결과에 없다. */
    public Map<Long, DoseRecordType> findTypes(List<Dose> doses) {
        return findAllOf(doses)
            .stream()
            .collect(Collectors.toMap(DoseRecord::getDoseId, DoseRecord::getType));
    }

    public boolean existsByPrescriptions(List<Long> prescriptionIds) {
        return doseRecordRepository.existsByPrescriptionIds(prescriptionIds, EntityStatus.ACTIVE);
    }

    private List<DoseRecord> findAllOf(List<Dose> doses) {
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();

        return doseRecordRepository.findAllByDoseIdInAndStatus(doseIds, EntityStatus.ACTIVE);
    }

}
