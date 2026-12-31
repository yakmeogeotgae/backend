package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.application.MedicineService;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.dto.request.MedicineRegisterRequest;
import com.yakmeogeotgae.medication.dto.request.MedicineUpdateRequest;
import com.yakmeogeotgae.medication.dto.response.MedicineResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class MedicineController extends MedicineControllerDocs {

    private final MedicineService medicineService;

    @Override
    @PostMapping("/families/{familyId}/medicines")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MedicineResponse> registerMedicine(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody MedicineRegisterRequest request
    ) {
        Medicine medicine = medicineService.registerMedicine(memberId, familyId, request.toNewMedicine());

        return ApiResponse.success(MedicineResponse.from(medicine));
    }

    @Override
    @GetMapping("/families/{familyId}/medicines")
    public ApiResponse<List<MedicineResponse>> findMedicines(@AuthMember Long memberId, @PathVariable Long familyId) {
        List<MedicineResponse> medicines = medicineService.findMedicines(memberId, familyId)
            .stream()
            .map(MedicineResponse::from)
            .toList();

        return ApiResponse.success(medicines);
    }

    @Override
    @PutMapping("/families/{familyId}/medicines/{medicineId}")
    public ApiResponse<MedicineResponse> updateMedicine(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long medicineId,
        @Valid @RequestBody MedicineUpdateRequest request
    ) {
        Medicine medicine = medicineService.updateMedicine(memberId, familyId, request.toUpdateMedicine(medicineId));

        return ApiResponse.success(MedicineResponse.from(medicine));
    }

    @Override
    @DeleteMapping("/families/{familyId}/medicines/{medicineId}")
    public ApiResponse<Void> deleteMedicine(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long medicineId
    ) {
        medicineService.deleteMedicine(memberId, familyId, medicineId);

        return ApiResponse.success();
    }

}
