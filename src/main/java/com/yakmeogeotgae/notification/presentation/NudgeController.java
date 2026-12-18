package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.application.NudgeService;
import com.yakmeogeotgae.notification.dto.request.NudgeSendRequest;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class NudgeController extends NudgeControllerDocs {

    private final NudgeService nudgeService;

    @Override
    @PostMapping("/families/{familyId}/doses/{doseId}/nudges")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Void> sendNudge(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long doseId,
        @Valid @RequestBody NudgeSendRequest request
    ) {
        nudgeService.sendNudge(memberId, familyId, doseId, request.toNewNudge());

        return ApiResponse.success();
    }

    @Override
    @GetMapping("/families/{familyId}/nudge-receivers")
    public ApiResponse<List<ReceiverToNudge>> findReceivers(@AuthMember Long memberId, @PathVariable Long familyId) {
        List<ReceiverToNudge> receivers = nudgeService.findReceivers(memberId, familyId);

        return ApiResponse.success(receivers);
    }

}
