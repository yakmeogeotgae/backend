package com.yakmeogeotgae.pet.presentation;

import com.yakmeogeotgae.pet.application.PetService;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.dto.request.PetRegisterRequest;
import com.yakmeogeotgae.pet.dto.request.PetSendToStarRequest;
import com.yakmeogeotgae.pet.dto.request.PetUpdateRequest;
import com.yakmeogeotgae.pet.dto.response.PetResponse;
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
        Pet pet = petService.registerPet(memberId, familyId, request.toNewPet());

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

    @Override
    @PatchMapping("/families/{familyId}/pets/{petId}")
    public ApiResponse<PetResponse> updatePet(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId,
        @Valid @RequestBody PetUpdateRequest request
    ) {
        Pet pet = petService.updatePet(memberId, familyId, request.toUpdatePet(petId));

        return ApiResponse.success(PetResponse.from(pet));
    }

    @Override
    @DeleteMapping("/families/{familyId}/pets/{petId}")
    public ApiResponse<Void> deletePet(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId
    ) {
        petService.deletePet(memberId, familyId, petId);

        return ApiResponse.success();
    }

    @Override
    @PostMapping("/families/{familyId}/star-pets")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PetResponse> sendPetToStar(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @Valid @RequestBody PetSendToStarRequest request
    ) {
        Pet pet = petService.sendPetToStar(memberId, familyId, request.petId());

        return ApiResponse.success(PetResponse.from(pet));
    }

    @Override
    @GetMapping("/families/{familyId}/star-pets")
    public ApiResponse<List<PetResponse>> findStarPets(@AuthMember Long memberId, @PathVariable Long familyId) {
        List<PetResponse> starPets = petService.findStarPets(memberId, familyId)
            .stream()
            .map(PetResponse::from)
            .toList();

        return ApiResponse.success(starPets);
    }

    @Override
    @DeleteMapping("/families/{familyId}/star-pets/{petId}")
    public ApiResponse<Void> bringPetBack(
        @AuthMember Long memberId,
        @PathVariable Long familyId,
        @PathVariable Long petId
    ) {
        petService.bringPetBack(memberId, familyId, petId);

        return ApiResponse.success();
    }

}
