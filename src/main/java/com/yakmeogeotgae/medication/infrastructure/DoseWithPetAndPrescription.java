package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.pet.domain.Pet;

/** 복용과 그 반려동물, 처방을 쿼리 한 번으로 읽은 한 줄. */
public interface DoseWithPetAndPrescription {

    Dose getDose();

    Pet getPet();

    Prescription getPrescription();

}
