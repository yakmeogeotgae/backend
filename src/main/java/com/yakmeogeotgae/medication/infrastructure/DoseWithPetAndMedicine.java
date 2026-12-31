package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.pet.domain.Pet;

/** 복용과 그 반려동물, 약을 쿼리 한 번으로 읽은 한 줄. */
public interface DoseWithPetAndMedicine {

    Dose getDose();

    Pet getPet();

    Medicine getMedicine();

}
