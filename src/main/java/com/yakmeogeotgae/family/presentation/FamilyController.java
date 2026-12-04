package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.InvitedFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyJoinRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyMemberResponse;
import com.yakmeogeotgae.family.presentation.dto.FamilyResponse;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeResponse;
import com.yakmeogeotgae.family.presentation.dto.InvitedFamilyResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class FamilyController extends FamilyControllerDocs {

    private final FamilyService familyService;

    @Override
    @PostMapping("/families")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FamilyResponse> createFamily(
        @AuthMember Long memberId,
        @Valid @RequestBody FamilyCreateRequest request
    ) {
        Family family = familyService.createFamily(memberId, request.toNewFamily());

        return ApiResponse.success(FamilyResponse.of(family, memberId));
    }

    @Override
    @GetMapping("/families")
    public ApiResponse<List<FamilyResponse>> findFamilies(@AuthMember Long memberId) {
        List<FamilyResponse> families = familyService.findFamilies(memberId)
            .stream()
            .map(family -> FamilyResponse.of(family, memberId))
            .toList();

        return ApiResponse.success(families);
    }

    @Override
    @GetMapping("/families/{familyId}/members")
    public ApiResponse<List<FamilyMemberResponse>> findMembers(
        @AuthMember Long memberId,
        @PathVariable Long familyId
    ) {
        FamilyWithMembers familyWithMembers = familyService.findMembers(memberId, familyId);
        List<FamilyMemberResponse> members = familyWithMembers.members()
            .stream()
            .map(member -> FamilyMemberResponse.of(member, familyWithMembers.family()))
            .toList();

        return ApiResponse.success(members);
    }

    @Override
    @PostMapping("/families/{familyId}/invite-codes")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InviteCodeResponse> issueInviteCode(@AuthMember Long memberId, @PathVariable Long familyId) {
        InviteCode inviteCode = familyService.issueInviteCode(memberId, familyId);

        return ApiResponse.success(InviteCodeResponse.from(inviteCode));
    }

    @Override
    @GetMapping("/families/{familyId}/invite-codes")
    public ApiResponse<List<InviteCodeResponse>> findInviteCodes(
        @AuthMember Long memberId,
        @PathVariable Long familyId
    ) {
        List<InviteCodeResponse> inviteCodes = familyService.findInviteCodes(memberId, familyId)
            .stream()
            .map(InviteCodeResponse::from)
            .toList();

        return ApiResponse.success(inviteCodes);
    }

    @Override
    @PostMapping("/invite-code-checks")
    public ApiResponse<InvitedFamilyResponse> findInvitedFamily(
        @AuthMember Long memberId,
        @Valid @RequestBody InviteCodeCheckRequest request
    ) {
        InvitedFamily invitedFamily = familyService.findInvitedFamily(memberId, request.toCheckInviteCode());

        return ApiResponse.success(InvitedFamilyResponse.from(invitedFamily));
    }

    @Override
    @PostMapping("/families/{familyId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FamilyResponse> joinFamily(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody FamilyJoinRequest request
    ) {
        Family family = familyService.joinFamily(memberId, request.toJoinFamily(familyId));

        return ApiResponse.success(FamilyResponse.of(family, memberId));
    }

}
