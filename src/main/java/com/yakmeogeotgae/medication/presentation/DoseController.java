package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.application.DoseService;
import com.yakmeogeotgae.medication.presentation.dto.DoseFindRequest;
import com.yakmeogeotgae.medication.presentation.dto.DoseResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class DoseController extends DoseControllerDocs {

    private final DoseService doseService;

    @Override
    @GetMapping("/families/{familyId}/doses")
    public ApiResponse<List<DoseResponse>> findDoses(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        DoseFindRequest request
    ) {
        List<DoseResponse> doses = doseService.findDoses(memberId, familyId, request.toFindDose())
            .stream()
            .map(DoseResponse::from)
            .toList();

        return ApiResponse.success(doses);
    }

}
