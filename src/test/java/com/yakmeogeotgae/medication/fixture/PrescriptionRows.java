package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;

public final class PrescriptionRows {

    private PrescriptionRows() {
    }

    public static Prescription save(PrescriptionRepository prescriptionRepository, Long petId, Long medicineId) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .create()
        );
    }

}
