package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.application.DoseService;
import com.yakmeogeotgae.medication.dto.query.FindDose;
import com.yakmeogeotgae.medication.dto.query.FindDoseMark;
import com.yakmeogeotgae.medication.dto.request.DoseRecordCreateRequest;
import com.yakmeogeotgae.medication.dto.request.DoseSkipRequest;
import com.yakmeogeotgae.medication.dto.response.DoseResponse;
import com.yakmeogeotgae.medication.dto.result.DailyDoseMark;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class DoseController extends DoseControllerDocs {

    private final DoseService doseService;

    @Override
    @GetMapping("/families/{familyId}/doses")
    public ApiResponse<List<DoseResponse>> findDoses(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @RequestParam(required = false) Long petId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        List<DoseResponse> doses = doseService.findDoses(memberId, familyId, FindDose.of(petId, date))
            .stream()
            .map(DoseResponse::from)
            .toList();

        return ApiResponse.success(doses);
    }

    @Override
    @GetMapping("/families/{familyId}/dose-marks")
    public ApiResponse<List<DailyDoseMark>> findDoseMarks(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @RequestParam(required = false) Long petId,
        @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month
    ) {
        List<DailyDoseMark> marks = doseService.findDoseMarks(memberId, familyId, FindDoseMark.of(petId, month));

        return ApiResponse.success(marks);
    }

    @Override
    @PostMapping("/families/{familyId}/doses/{doseId}/record")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DoseRecordSummary> recordDose(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long doseId,
        @Valid @RequestBody DoseRecordCreateRequest request
    ) {
        DoseRecordSummary record = doseService.recordDose(memberId, familyId, doseId, request.toNewDoseRecord());

        return ApiResponse.success(record);
    }

    @Override
    @PostMapping("/families/{familyId}/doses/{doseId}/skip")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DoseRecordSummary> skipDose(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long doseId,
        @RequestBody DoseSkipRequest request
    ) {
        DoseRecordSummary record = doseService.recordDose(memberId, familyId, doseId, request.toNewDoseRecord());

        return ApiResponse.success(record);
    }

    @Override
    @DeleteMapping("/families/{familyId}/doses/{doseId}/record")
    public ApiResponse<Void> cancelDoseRecord(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long doseId
    ) {
        doseService.cancelDoseRecord(memberId, familyId, doseId);

        return ApiResponse.success();
    }

}
