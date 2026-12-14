package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetReader;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionReader {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final PetReader petReader;
    private final FamilyReader familyReader;

    /** 반려동물의 처방 하나를 찾는다. 없거나 다른 반려동물의 처방이면 거절한다. */
    public Prescription findOfPet(Long petId, Long prescriptionId) {
        return prescriptionRepository.findByIdAndPetIdAndStatus(prescriptionId, petId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 반려동물의 진행 중인 처방을 찾는다. */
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

    /** 반려동물의 종료한 처방을 찾는다. */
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

    /** 반려동물의 처방을 찾는다. 종료한 처방도 있다. 순서는 정하지 않았다. */
    public List<Prescription> findByPet(Long petId) {
        return prescriptionRepository.findAllByPetIdAndStatus(petId, EntityStatus.ACTIVE);
    }

    /** 그날이 먹이는 날인 진행 중인 처방을 모두 찾는다. 삭제한 가족의 처방은 없다(R-MED-26). 순서는 정하지 않았다. */
    public List<Prescription> findDoseDay(LocalDate date) {
        List<Prescription> prescriptions = prescriptionRepository
            .findAllByProgressStatusAndStatus(PrescriptionProgressStatus.ACTIVE, EntityStatus.ACTIVE)
            .stream()
            .filter(prescription -> prescription.isDoseDay(date))
            .toList();
        Set<Long> petIds = findPetIdsInFamily(prescriptions);

        return prescriptions.stream()
            .filter(prescription -> petIds.contains(prescription.getPetId()))
            .toList();
    }

    /** 그 약의 처방이 있는지 확인한다. 종료한 처방도 센다(RX-19). */
    public boolean existsByMedicine(Long medicineId) {
        return prescriptionRepository.existsByMedicineIdAndStatus(medicineId, EntityStatus.ACTIVE);
    }

    /** 처방의 복용 시각을 이른 시각부터 찾는다. */
    public List<DoseTime> findDoseTimes(Long prescriptionId) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatusOrderByDoseTime_TimeAsc(prescriptionId, EntityStatus.ACTIVE)
            .stream()
            .map(PrescriptionDoseTime::getDoseTime)
            .toList();
    }

    /** 처방 여럿의 복용 시각을 처방 id와 함께 한 번에 찾는다. 이른 시각부터 있다. */
    public List<PrescriptionDoseTime> findPrescriptionDoseTimes(List<Long> prescriptionIds) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdInAndStatusOrderByDoseTime_TimeAsc(prescriptionIds, EntityStatus.ACTIVE);
    }

    /** 처방 여럿의 복용 시각을 한 번에 찾아 처방 id마다 묶는다. 처방마다 이른 시각부터 있다. */
    public Map<Long, List<DoseTime>> findDoseTimesByPrescription(List<Long> prescriptionIds) {
        return findPrescriptionDoseTimes(prescriptionIds).stream()
            .collect(
                Collectors.groupingBy(
                    PrescriptionDoseTime::getPrescriptionId,
                    Collectors.mapping(PrescriptionDoseTime::getDoseTime, Collectors.toList())
                )
            );
    }

    /** 처방의 반려동물 가운데 가족이 삭제되지 않은 반려동물의 id를 찾는다. */
    private Set<Long> findPetIdsInFamily(List<Prescription> prescriptions) {
        List<Long> petIds = prescriptions.stream()
            .map(Prescription::getPetId)
            .distinct()
            .toList();
        List<Pet> pets = petReader.findByIds(petIds);
        List<Long> familyIds = pets.stream()
            .map(Pet::getFamilyId)
            .distinct()
            .toList();
        Set<Long> existingFamilyIds = familyReader.findByIds(familyIds)
            .stream()
            .map(Family::getId)
            .collect(Collectors.toSet());

        return pets.stream()
            .filter(pet -> existingFamilyIds.contains(pet.getFamilyId()))
            .map(Pet::getId)
            .collect(Collectors.toSet());
    }

}
