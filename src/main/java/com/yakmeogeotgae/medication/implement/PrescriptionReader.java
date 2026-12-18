package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionReader {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final MedicineReader medicineReader;

    public Prescription findInPet(Long petId, Long prescriptionId) {
        return prescriptionRepository.findByIdAndPetIdAndStatus(prescriptionId, petId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public Prescription findActive(Long petId, Long prescriptionId) {
        return prescriptionRepository
            .findByIdAndPetIdAndProgressStatusAndStatus(
                prescriptionId,
                petId,
                PrescriptionProgressStatus.ACTIVE,
                EntityStatus.ACTIVE
            )
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public Prescription findEnded(Long petId, Long prescriptionId) {
        return prescriptionRepository
            .findByIdAndPetIdAndProgressStatusAndStatus(
                prescriptionId,
                petId,
                PrescriptionProgressStatus.ENDED,
                EntityStatus.ACTIVE
            )
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public List<PrescriptionDetail> findDetailsByPet(Long petId) {
        List<Prescription> prescriptions = prescriptionRepository.findAllByPetIdAndStatus(petId, EntityStatus.ACTIVE);
        List<Long> medicineIds = prescriptions.stream()
            .map(Prescription::getMedicineId)
            .distinct()
            .toList();
        List<Medicine> medicines = medicineReader.findPrescribed(medicineIds);
        Map<Long, List<DoseTime>> doseTimes = findDoseTimesByPrescription(prescriptions);

        return PrescriptionDetail.of(prescriptions, medicines, doseTimes);
    }

    /** 삭제한 가족의 처방은 없다. */
    public List<Prescription> findDoseDay(LocalDate date) {
        return prescriptionRepository.findByProgressStatus(PrescriptionProgressStatus.ACTIVE, EntityStatus.ACTIVE)
            .stream()
            .filter(prescription -> prescription.isDoseDay(date))
            .toList();
    }

    public boolean existsByMedicine(Long medicineId) {
        return prescriptionRepository.existsByMedicineIdAndStatus(medicineId, EntityStatus.ACTIVE);
    }

    public List<PrescriptionDoseTime> findPrescriptionDoseTimes(List<Long> prescriptionIds) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdInAndStatusOrderByDoseTime_TimeAsc(prescriptionIds, EntityStatus.ACTIVE);
    }

    private Map<Long, List<DoseTime>> findDoseTimesByPrescription(List<Prescription> prescriptions) {
        List<Long> prescriptionIds = prescriptions.stream()
            .map(Prescription::getId)
            .toList();
        List<PrescriptionDoseTime> doseTimes = findPrescriptionDoseTimes(prescriptionIds);

        return doseTimes.stream()
            .collect(
                Collectors.groupingBy(
                    PrescriptionDoseTime::getPrescriptionId,
                    Collectors.mapping(PrescriptionDoseTime::getDoseTime, Collectors.toList())
                )
            );
    }

}
