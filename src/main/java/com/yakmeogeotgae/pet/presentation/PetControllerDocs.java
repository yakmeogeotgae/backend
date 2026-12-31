package com.yakmeogeotgae.pet.presentation;

import com.yakmeogeotgae.pet.dto.request.PetRegisterRequest;
import com.yakmeogeotgae.pet.dto.request.PetSendToStarRequest;
import com.yakmeogeotgae.pet.dto.request.PetUpdateRequest;
import com.yakmeogeotgae.pet.dto.response.PetResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Pet", description = "반려동물")
public abstract class PetControllerDocs {

    @Operation(summary = "반려동물 등록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)에 반려동물을 등록한다. 가족의 구성원이면 가족장이 아니어도 한다.
        반려동물 이름은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다. 다른 가족의 반려동물과는 이름이 같아도 된다. 별로 보낸 반려동물의 이름도 겹치는 이름으로 센다.

        - `type`, `name`, `icon`이 없거나 `null`이거나 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 반려동물은 생기지 않는다.
        - 같은 가족에 같은 이름이나 영문 대소문자만 다른 이름의 반려동물이 있으면 PET_NAME_DUPLICATED(409)이고, 반려동물은 생기지 않는다.
        - 가족의 반려동물이 6마리이면 PET_LIMIT_REACHED(409)이고, 반려동물은 생기지 않는다. 별로 보낸 반려동물은 세지 않는다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<PetResponse> registerPet(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        PetRegisterRequest request
    );

    @Operation(summary = "가족의 반려동물 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족의 구성원일 때 그 가족의 반려동물을 돌려준다.
        반려동물마다 id, 종류, 이름, 아이콘을 알려 준다. 반려동물이 없으면 빈 목록이다. 별로 보낸 반려동물은 없다. 목록의 순서는 보장하지 않는다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<PetResponse>> findPets(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "반려동물 정보 수정", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)의 종류, 이름, 아이콘을 수정한다. 가족의 구성원이면 가족장이 아니어도 한다.
        바꾸지 않는 값도 지금의 값으로 보낸다. 반려동물 이름은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다. 별로 보낸 반려동물은 되돌린 뒤에 수정한다.

        - `type`, `name`, `icon`이 없거나 `null`이거나 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 반려동물은 바뀌지 않는다.
        - 같은 가족의 다른 반려동물에 같은 이름이나 영문 대소문자만 다른 이름이 있으면 PET_NAME_DUPLICATED(409)이고, 반려동물은 바뀌지 않는다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<PetResponse> updatePet(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "1") Long petId,
        PetUpdateRequest request
    );

    @Operation(summary = "반려동물 삭제", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족장일 때 잘못 등록한 반려동물을 삭제한다. 그 반려동물의 처방도 함께 삭제한다. 삭제한 반려동물은 목록에서 사라지고, 같은 이름으로 다시 등록할 수 있다. 별로 보낸 반려동물은 되돌린 뒤에 삭제한다.

        - 반려동물에게 먹임이나 건너뛰기 기록이 있으면 PET_HAS_RECORDS(409)이고, 반려동물은 삭제되지 않는다. 종료한 처방의 기록도 세고, 취소한 기록은 세지 않는다. 놓친 복용만 있으면 삭제한다.
        - 가족장이 아닌 구성원이 요청하면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> deletePet(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "1") Long petId
    );

    @Operation(summary = "반려동물 별로 보내기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족장일 때 세상을 떠난 반려동물(`petId`)을 별로 보낸다. 그 반려동물의 진행 중인 처방은 종료하고, 아직 먹이지 않은 복용은 없앤다. 놓친 복용과 기록은 남는다. 되돌려도 종료한 처방은 다시 시작하지 않고 없앤 복용은 다시 생기지 않는다.
        별로 보낸 반려동물은 가족의 반려동물 목록에서 사라지고 별로 보낸 반려동물 목록에 보인다. 정보 수정과 삭제는 되돌린 뒤에 한다. 별로 보낸 반려동물의 이름으로는 같은 가족에 등록하거나 수정하지 못한다.

        - `petId`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목에 field와 reason이 있고, 반려동물은 바뀌지 않는다.
        - `petId`나 경로의 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 가족장이 아닌 구성원이 요청하면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 이미 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<PetResponse> sendPetToStar(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        PetSendToStarRequest request
    );

    @Operation(summary = "별로 보낸 반려동물 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족의 구성원일 때 그 가족의 별로 보낸 반려동물을 돌려준다.
        반려동물마다 id, 종류, 이름, 아이콘을 알려 준다. 별로 보낸 반려동물이 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<PetResponse>> findStarPets(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "별로 보낸 반려동물 되돌리기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족장일 때 별로 보낸 반려동물(`petId`)을 되돌린다.
        되돌린 반려동물은 가족의 반려동물 목록에 다시 보이고 별로 보낸 반려동물 목록에서 사라진다.

        - 가족의 반려동물이 6마리이면 PET_LIMIT_REACHED(409)이고, 반려동물은 별로 보낸 그대로다. 별로 보낸 반려동물은 세지 않는다.
        - 가족장이 아닌 구성원이 요청하면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보내지 않은 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> bringPetBack(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "1") Long petId
    );

}
