package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.application.InviteCodeService;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.request.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.dto.response.InviteCodeResponse;
import com.yakmeogeotgae.family.dto.response.InvitedFamilyResponse;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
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
class InviteCodeController extends InviteCodeControllerDocs {

    private final InviteCodeService inviteCodeService;

    @Override
    @PostMapping("/families/{familyId}/invite-code")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InviteCodeResponse> issueInviteCode(@AuthMember Long memberId, @PathVariable Long familyId) {
        InviteCode inviteCode = inviteCodeService.issueInviteCode(memberId, familyId);

        return ApiResponse.success(InviteCodeResponse.from(inviteCode));
    }

    @Override
    @GetMapping("/families/{familyId}/invite-code")
    public ApiResponse<InviteCodeResponse> findInviteCode(@AuthMember Long memberId, @PathVariable Long familyId) {
        InviteCodeResponse inviteCode = inviteCodeService.findInviteCode(memberId, familyId)
            .map(InviteCodeResponse::from)
            .orElse(null);

        return ApiResponse.success(inviteCode);
    }

    @Override
    @PostMapping("/invite-code-checks")
    public ApiResponse<InvitedFamilyResponse> findInvitedFamily(
        @AuthMember Long memberId,
        @Valid @RequestBody InviteCodeCheckRequest request
    ) {
        InvitedFamily invitedFamily = inviteCodeService.findInvitedFamily(memberId, request.toCheckInviteCode());

        return ApiResponse.success(InvitedFamilyResponse.from(invitedFamily));
    }

}
