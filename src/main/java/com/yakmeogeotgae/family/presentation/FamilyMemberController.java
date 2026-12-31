package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.application.FamilyMemberService;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.dto.request.FamilyJoinRequest;
import com.yakmeogeotgae.family.dto.response.BannedMemberResponse;
import com.yakmeogeotgae.family.dto.response.FamilyMemberResponse;
import com.yakmeogeotgae.family.dto.response.FamilyResponse;
import com.yakmeogeotgae.family.dto.response.RemovalNoticeResponse;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class FamilyMemberController extends FamilyMemberControllerDocs {

    private final FamilyMemberService familyMemberService;

    @Override
    @GetMapping("/families/{familyId}/members")
    public ApiResponse<List<FamilyMemberResponse>> findMembers(
        @AuthMember Long memberId,
        @PathVariable Long familyId
    ) {
        FamilyWithMembers familyWithMembers = familyMemberService.findMembers(memberId, familyId);
        List<FamilyMemberResponse> members = familyWithMembers.members()
            .stream()
            .map(member -> FamilyMemberResponse.of(member, familyWithMembers.family()))
            .toList();

        return ApiResponse.success(members);
    }

    @Override
    @PostMapping("/families/{familyId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FamilyResponse> joinFamily(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody FamilyJoinRequest request
    ) {
        Family family = familyMemberService.joinFamily(memberId, request.toJoinFamily(familyId));

        return ApiResponse.success(FamilyResponse.of(family, memberId));
    }

    @Override
    @DeleteMapping("/families/{familyId}/members/{memberId}")
    public ApiResponse<Void> removeMember(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable("memberId") Long targetMemberId
    ) {
        familyMemberService.removeMember(memberId, familyId, targetMemberId);

        return ApiResponse.success();
    }

    @Override
    @GetMapping("/families/{familyId}/bans")
    public ApiResponse<List<BannedMemberResponse>> findBannedMembers(
        @AuthMember Long memberId,
        @PathVariable Long familyId
    ) {
        List<BannedMemberResponse> bannedMembers = familyMemberService.findBannedMembers(memberId, familyId)
            .stream()
            .map(BannedMemberResponse::from)
            .toList();

        return ApiResponse.success(bannedMembers);
    }

    @Override
    @DeleteMapping("/families/{familyId}/bans/{memberId}")
    public ApiResponse<Void> unbanMember(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable("memberId") Long targetMemberId
    ) {
        familyMemberService.unbanMember(memberId, familyId, targetMemberId);

        return ApiResponse.success();
    }

    @Override
    @GetMapping("/removal-notices")
    public ApiResponse<List<RemovalNoticeResponse>> findRemovalNotices(@AuthMember Long memberId) {
        List<RemovalNoticeResponse> removalNotices = familyMemberService.findRemovalNotices(memberId)
            .stream()
            .map(RemovalNoticeResponse::from)
            .toList();

        return ApiResponse.success(removalNotices);
    }

    @Override
    @DeleteMapping("/removal-notices/{familyId}")
    public ApiResponse<Void> confirmRemovalNotice(@AuthMember Long memberId, @PathVariable Long familyId) {
        familyMemberService.confirmRemovalNotice(memberId, familyId);

        return ApiResponse.success();
    }

}
