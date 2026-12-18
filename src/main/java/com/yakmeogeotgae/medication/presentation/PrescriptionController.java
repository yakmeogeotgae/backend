package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.application.PrescriptionService;
import com.yakmeogeotgae.medication.dto.request.PrescriptionCreateRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionEndRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionUpdateRequest;
import com.yakmeogeotgae.medication.dto.response.PrescriptionResponse;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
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
class PrescriptionController extends PrescriptionControllerDocs {

    private final PrescriptionService prescriptionService;

    @Override
    @PostMapping("/families/{familyId}/pets/{petId}/prescriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PrescriptionResponse> prescribe(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @Valid @RequestBody PrescriptionCreateRequest request
    ) {
        PrescriptionDetail prescription = prescriptionService.prescribe(
            memberId,
            familyId,
            petId,
            request.toNewPrescription()
        );

        return ApiResponse.success(PrescriptionResponse.from(prescription));
    }

    @Override
    @GetMapping("/families/{familyId}/pets/{petId}/prescriptions")
    public ApiResponse<List<PrescriptionResponse>> findPrescriptions(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId
    ) {
        List<PrescriptionResponse> prescriptions = prescriptionService.findPrescriptions(memberId, familyId, petId)
            .stream()
            .map(PrescriptionResponse::from)
            .toList();

        return ApiResponse.success(prescriptions);
    }

    @Override
    @PutMapping("/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}")
    public ApiResponse<PrescriptionResponse> updatePrescription(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @PathVariable Long prescriptionId,
        @Valid @RequestBody PrescriptionUpdateRequest request
    ) {
        PrescriptionDetail prescription = prescriptionService.updatePrescription(
            memberId,
            familyId,
            petId,
            request.toUpdatePrescription(prescriptionId)
        );

        return ApiResponse.success(PrescriptionResponse.from(prescription));
    }

    @Override
    @DeleteMapping("/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}")
    public ApiResponse<Void> deletePrescription(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @PathVariable Long prescriptionId
    ) {
        prescriptionService.deletePrescription(memberId, familyId, petId, prescriptionId);

        return ApiResponse.success();
    }

    @Override
    @PostMapping("/families/{familyId}/pets/{petId}/ended-prescriptions")
    public ApiResponse<Void> endPrescription(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @Valid @RequestBody PrescriptionEndRequest request
    ) {
        prescriptionService.endPrescription(memberId, familyId, petId, request.prescriptionId());

        return ApiResponse.success();
    }

    @Override
    @DeleteMapping("/families/{familyId}/pets/{petId}/ended-prescriptions/{prescriptionId}")
    public ApiResponse<Void> reactivatePrescription(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @PathVariable Long prescriptionId
    ) {
        prescriptionService.reactivatePrescription(memberId, familyId, petId, prescriptionId);

        return ApiResponse.success();
    }

}
