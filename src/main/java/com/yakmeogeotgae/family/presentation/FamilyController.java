package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.dto.request.FamilyCreateRequest;
import com.yakmeogeotgae.family.dto.request.FamilyRenameRequest;
import com.yakmeogeotgae.family.dto.response.FamilyResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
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
    @PatchMapping("/families/{familyId}")
    public ApiResponse<FamilyResponse> renameFamily(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody FamilyRenameRequest request
    ) {
        Family family = familyService.renameFamily(memberId, request.toRenameFamily(familyId));

        return ApiResponse.success(FamilyResponse.of(family, memberId));
    }

    @Override
    @DeleteMapping("/families/{familyId}")
    public ApiResponse<Void> deleteFamily(@AuthMember Long memberId, @PathVariable Long familyId) {
        familyService.deleteFamily(memberId, familyId);

        return ApiResponse.success();
    }

}
