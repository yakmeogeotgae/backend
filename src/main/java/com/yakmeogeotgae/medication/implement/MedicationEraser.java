package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.family.domain.FamilyDeleted;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MedicationEraser {

    private final DoseRecordRepository doseRecordRepository;
    private final DoseRepository doseRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;

    /** 외래 키로 가리키는 쪽부터 지운다. 복용을 가리키는 잔소리 다음이고, 처방이 가리키는 반려동물보다 먼저다. */
    @EventListener
    @Order(2)
    @Transactional
    public void eraseAllOfFamily(FamilyDeleted familyDeleted) {
        Long familyId = familyDeleted.familyId();

        doseRecordRepository.deleteAllByFamilyId(familyId);
        doseRepository.deleteAllByFamilyId(familyId);
        prescriptionDoseTimeRepository.deleteAllByFamilyId(familyId);
        prescriptionRepository.deleteAllByFamilyId(familyId);
        medicineRepository.deleteAllByFamilyId(familyId);
    }

}
