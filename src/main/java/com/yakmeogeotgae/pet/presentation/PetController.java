package com.yakmeogeotgae.pet.presentation;

import com.yakmeogeotgae.pet.application.PetService;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.presentation.dto.PetRegisterRequest;
import com.yakmeogeotgae.pet.presentation.dto.PetResponse;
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
class PetController extends PetControllerDocs {

    private final PetService petService;

    @Override
    @PostMapping("/families/{familyId}/pets")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PetResponse> registerPet(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody PetRegisterRequest request
    ) {
        Pet pet = petService.registerPet(memberId, request.toNewPet(familyId));

        return ApiResponse.success(PetResponse.from(pet));
    }

    @Override
    @GetMapping("/families/{familyId}/pets")
    public ApiResponse<List<PetResponse>> findPets(@AuthMember Long memberId, @PathVariable Long familyId) {
        List<PetResponse> pets = petService.findPets(memberId, familyId)
            .stream()
            .map(PetResponse::from)
            .toList();

        return ApiResponse.success(pets);
    }

}
