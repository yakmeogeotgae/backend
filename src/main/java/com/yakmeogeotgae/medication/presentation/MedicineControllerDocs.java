package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.dto.request.MedicineRegisterRequest;
import com.yakmeogeotgae.medication.dto.request.MedicineUpdateRequest;
import com.yakmeogeotgae.medication.dto.response.MedicineResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Medicine", description = "약")
public abstract class MedicineControllerDocs {

    @Operation(summary = "약 등록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 약 목록에 약을 등록한다. 가족의 구성원이면 가족장이 아니어도 한다.
        약 이름은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다. 다른 가족의 약과는 이름이 같아도 된다. 메모는 보낸 그대로 저장하고, 없으면 응답에 `memo`가 없다.

        - `name`, `unit`이 없거나 `null`이거나 규칙에 맞지 않거나, `memo`가 200자를 넘으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 약은 생기지 않는다.
        - 같은 가족에 같은 이름이나 영문 대소문자만 다른 이름의 약이 있으면 MEDICINE_NAME_DUPLICATED(409)이고, 약은 생기지 않는다.
        - 가족의 약이 50개이면 MEDICINE_LIMIT_REACHED(409)이고, 약은 생기지 않는다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<MedicineResponse> registerMedicine(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        MedicineRegisterRequest request
    );

    @Operation(summary = "가족의 약 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족의 구성원일 때 그 가족의 약 목록을 돌려준다.
        약마다 id, 이름, 용량 단위를 알려 주고, 메모는 적은 약에만 있다. 약이 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<MedicineResponse>> findMedicines(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "약 수정", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족(`familyId`)의 약(`medicineId`)을 고친다. 가족의 구성원이면 가족장이 아니어도 한다.
        바꾸지 않는 값도 지금의 값으로 보낸다. `memo`를 보내지 않거나 `null`로 보내면 메모가 지워진다. 약 이름은 등록과 같이 공백을 정리해 저장한다.
        처방한 적이 있는 약(삭제하지 않은 처방이 있는 약)은 메모만 고친다. 이름과 단위는 지금의 값으로 보낸다.

        - `name`, `unit`이 없거나 `null`이거나 규칙에 맞지 않거나, `memo`가 200자를 넘으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 약은 바뀌지 않는다.
        - 같은 가족의 다른 약과 같은 이름이나 영문 대소문자만 다른 이름이면 MEDICINE_NAME_DUPLICATED(409)이고, 약은 바뀌지 않는다.
        - 처방한 적이 있는 약의 이름이나 단위를 바꾸면(영문 대소문자만 바꾸는 것도) MEDICINE_ALREADY_PRESCRIBED(409)이고, 약은 바뀌지 않는다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 약이 없거나 삭제했거나 다른 가족의 약이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<MedicineResponse> updateMedicine(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "약 id", example = "1") Long medicineId,
        MedicineUpdateRequest request
    );

    @Operation(summary = "약 삭제", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 가족장이 가족(`familyId`)의 약(`medicineId`)을 삭제한다. 삭제한 약의 이름으로는 다시 등록한다.
        처방한 적이 없는 약만 삭제한다. 삭제한 처방만 있는 약은 처방한 적이 없는 약이다.

        - 처방한 적이 있는 약이면 MEDICINE_ALREADY_PRESCRIBED(409)이고, 약은 삭제되지 않는다.
        - 가족장이 아닌 구성원이 요청하면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니거나, 약이 없거나 이미 삭제했거나 다른 가족의 약이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> deleteMedicine(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "약 id", example = "1") Long medicineId
    );

}
