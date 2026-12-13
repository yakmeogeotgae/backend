package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;

public final class MedicineRows {

    private MedicineRows() {
    }

    public static Medicine save(MedicineRepository medicineRepository, Long familyId) {
        return medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .create()
        );
    }

}
