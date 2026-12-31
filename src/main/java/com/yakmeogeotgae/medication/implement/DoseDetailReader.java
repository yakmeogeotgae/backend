package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.dto.result.DoseDetail;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseDetailReader {

    private final PrescriptionRepository prescriptionRepository;
    private final DoseReader doseReader;
    private final DoseRecordReader doseRecordReader;
    private final MedicineReader medicineReader;

    /** 종료한 처방의 복용은 찾고 삭제한 처방의 복용은 찾지 않는다. */
    public List<DoseDetail> findOn(List<Pet> pets, LocalDate date, LocalDateTime now) {
        List<Dose> doses = doseReader.findScheduledOn(pets, date);
        List<Long> prescriptionIds = doses.stream()
            .map(Dose::getPrescriptionId)
            .distinct()
            .toList();
        List<Prescription> prescriptions = prescriptionRepository.findAllById(prescriptionIds);
        List<Long> medicineIds = prescriptions.stream()
            .map(Prescription::getMedicineId)
            .distinct()
            .toList();
        List<Medicine> medicines = medicineReader.findPrescribed(medicineIds);
        Map<Long, DoseRecordSummary> records = doseRecordReader.findSummaries(doses);

        return DoseDetail.of(doses, pets, prescriptions, medicines, records, now);
    }

}
