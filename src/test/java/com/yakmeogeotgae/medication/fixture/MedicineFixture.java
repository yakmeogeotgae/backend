package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.MedicineName;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import org.springframework.test.util.ReflectionTestUtils;

public final class MedicineFixture {

    private Long id;
    private Long familyId = 1L;
    private String name = "아포퀠 5.4mg";
    private DoseUnit unit = DoseUnit.TABLET;
    private String memo;

    private MedicineFixture() {
    }

    public static MedicineFixture medicine() {
        return new MedicineFixture();
    }

    /** 저장하지 않고 id가 있는 약이 필요할 때 쓴다. 저장할 약에는 쓰지 않는다. */
    public MedicineFixture id(Long id) {
        this.id = id;
        return this;
    }

    public MedicineFixture familyId(Long familyId) {
        this.familyId = familyId;
        return this;
    }

    public MedicineFixture name(String name) {
        this.name = name;
        return this;
    }

    public MedicineFixture unit(DoseUnit unit) {
        this.unit = unit;
        return this;
    }

    public MedicineFixture memo(String memo) {
        this.memo = memo;
        return this;
    }

    public Medicine create() {
        Medicine medicine = Medicine.register(familyId, new MedicineName(name), unit, memo);

        if (id != null) {
            ReflectionTestUtils.setField(medicine, "id", id);
        }

        return medicine;
    }

    public static Medicine saveMedicine(MedicineRepository medicineRepository, Long familyId) {
        return medicineRepository.saveAndFlush(
            medicine()
                .familyId(familyId)
                .create()
        );
    }

}
