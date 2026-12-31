package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.dto.request.PrescriptionCreateRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionEndRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionUpdateRequest;
import com.yakmeogeotgae.medication.dto.response.PrescriptionResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Prescription", description = "처방")
public abstract class PrescriptionControllerDocs {

    @Operation(summary = "처방 걸기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)에게 그 가족의 약을 건다. 가족의 구성원이면 가족장이 아니어도 한다.
        반복 방식(`repeatType`)이 쓰는 값만 저장하고, 쓰지 않는 값은 보내도 버린다. 응답에는 그 방식이 쓰는 값만 있다. 복용 시각은 이른 시각부터, 요일은 월요일부터 돌려준다. 끝나는 날이 없으면 응답에 `endDate`가 없다. 며칠마다의 기준일(`intervalStartDate`)은 시작일이다.

        - `medicineId`, `repeatType`, `doseTimes`, `time`, `amount`, `startDate`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다.
        - `repeatType`이나 `weekdays`가 정한 값이 아니면 DEFAULT_VALIDATION_FAILED(400)다.
        - 요일 지정의 요일이 없거나 비었거나, 며칠마다의 날수가 없거나 2보다 작거나, 매달 같은 날의 날짜가 없거나 1~31이 아니면 DEFAULT_VALIDATION_FAILED(400)다.
        - `doseTimes`가 비었거나 10개보다 많거나 같은 시각이 두 번 있거나, 양이 0 이하이거나 999.9보다 크거나 소수 둘째 자리가 있으면 DEFAULT_VALIDATION_FAILED(400)다.
        - 시작일이 오늘보다 앞이거나, 끝나는 날이 시작일보다 앞이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 400 DEFAULT_VALIDATION_FAILED에는 오류 항목마다 field와 reason이 있고, 처방은 생기지 않는다.
        - `time`이 `HH:mm` 형식이 아니거나 날짜가 `YYYY-MM-DD` 형식이 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 그 반려동물에게 같은 약의 진행 중인 처방이 이미 있으면 PRESCRIPTION_ALREADY_ACTIVE(409)이고, 처방은 생기지 않는다. 종료한 처방의 약은 다시 건다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 약이 없거나 삭제했거나 다른 가족의 약이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<PrescriptionResponse> prescribe(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId,
        PrescriptionCreateRequest request
    );

    @Operation(summary = "처방 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)의 처방을 본다. 가족의 구성원이면 가족장이 아니어도 한다.
        진행 중인 처방(`progressStatus`가 `ACTIVE`)과 종료한 처방(`ENDED`)을 함께 준다. 삭제한 처방은 없다. 처방마다 모양은 처방 걸기의 응답과 같고, 복용 시각은 이른 시각부터 있다.
        처방의 순서는 보장하지 않는다. 나눠 주지 않고 한 번에 모두 준다. 처방이 없으면 빈 목록이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id, 반려동물 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<PrescriptionResponse>> findPrescriptions(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId
    );

    @Operation(summary = "처방 수정", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)의 진행 중인 처방(`prescriptionId`)을 수정한다. 가족의 구성원이면 가족장이 아니어도 한다.
        반복 일정, 복용 시각, 끝나는 날을 통째로 바꾼다. 약과 시작일은 바꾸지 못한다. `endDate`를 빼거나 `null`로 보내면 끝나는 날이 없어진다.
        반복 방식(`repeatType`)이 쓰는 값만 저장하고, 쓰지 않는 값은 보내도 버린다. 며칠마다이면 다음에 먹일 날(`nextDoseDate`)을 늘 보내고, 그날이 기준일(`intervalStartDate`)이 된다.

        - `repeatType`, `doseTimes`, `time`, `amount`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다.
        - `repeatType`이나 `weekdays`가 정한 값이 아니면 DEFAULT_VALIDATION_FAILED(400)다.
        - 요일 지정의 요일이 없거나 비었거나, 며칠마다의 날수가 없거나 2보다 작거나, 매달 같은 날의 날짜가 없거나 1~31이 아니면 DEFAULT_VALIDATION_FAILED(400)다.
        - 며칠마다의 `nextDoseDate`가 없거나 오늘이거나 그 앞이면 DEFAULT_VALIDATION_FAILED(400)다.
        - `doseTimes`가 비었거나 10개보다 많거나 같은 시각이 두 번 있거나, 양이 0 이하이거나 999.9보다 크거나 소수 둘째 자리가 있으면 DEFAULT_VALIDATION_FAILED(400)다.
        - 끝나는 날이 오늘보다 앞이거나 시작일보다 앞이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 400 DEFAULT_VALIDATION_FAILED에는 오류 항목마다 field와 reason이 있고, 처방은 바뀌지 않는다.
        - `time`이 `HH:mm` 형식이 아니거나 날짜가 `YYYY-MM-DD` 형식이 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 처방이 없거나 삭제됐거나 그 반려동물의 처방이 아니거나 종료한 처방이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<PrescriptionResponse> updatePrescription(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId,
        @Parameter(description = "처방 id", example = "10") Long prescriptionId,
        PrescriptionUpdateRequest request
    );

    @Operation(summary = "처방 삭제", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)에게 잘못 건 처방(`prescriptionId`)을 삭제한다. 가족의 구성원이면 가족장이 아니어도 한다.
        처방의 복용 시각과 복용도 함께 삭제한다. 삭제한 뒤에는 같은 약을 같은 반려동물에게 다시 걸 수 있다. 응답의 `data`는 `null`이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 처방이 없거나 이미 삭제했거나 경로의 반려동물의 처방이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 처방에 먹임이나 건너뛰기 기록이 있으면 PRESCRIPTION_HAS_RECORDS(409)이고, 처방은 삭제되지 않는다. 취소한 기록은 세지 않는다. 놓친 복용만 있으면 삭제한다.
        - 가족 id, 반려동물 id, 처방 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> deletePrescription(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId,
        @Parameter(description = "처방 id", example = "10") Long prescriptionId
    );

    @Operation(summary = "처방 종료", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)의 진행 중인 처방(`prescriptionId`)을 종료한다. 가족의 구성원이면 가족장이 아니어도 한다.
        종료한 처방은 지우지 않고 남는다. 종료한 처방의 약은 같은 반려동물에게 다시 건다.
        예정 시각이 종료한 시각보다 뒤이고 기록이 없는 복용은 삭제되어 복용 목록에 없다. 그 복용의 먹임과 건너뛰기 요청은 DEFAULT_NOT_FOUND(404)다. 기록이 있는 복용은 남는다.

        - `prescriptionId`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목에 field와 reason이 있고, 처방은 바뀌지 않는다.
        - `prescriptionId`나 경로의 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 처방이 없거나 삭제됐거나 다른 반려동물의 처방이거나 이미 종료한 처방이면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> endPrescription(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId,
        PrescriptionEndRequest request
    );

    @Operation(summary = "처방 다시 활성화", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 반려동물(`petId`)의 종료한 처방(`prescriptionId`)을 다시 활성화한다. 가족의 구성원이면 가족장이 아니어도 한다.
        다시 활성화한 처방은 다시 활성화한 날의 다음 날부터 새로 시작해, 시작일과 며칠마다의 기준일이 다음 날이 된다. 끝나는 날이 새 시작일보다 앞이면 없어지고, 새 시작일이거나 그 뒤이면 그대로다. 다시 활성화한 날에는 복용이 생기지 않는다. 약, 복용 시각, 반복 방식은 바뀌지 않는다. 요청 본문이 없고 응답의 `data`는 `null`이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이거나 별로 보낸 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 처방이 없거나 삭제됐거나 그 반려동물의 처방이 아니거나 이미 진행 중인 처방이면 DEFAULT_NOT_FOUND(404)다.
        - 그 반려동물에게 같은 약의 진행 중인 처방이 있으면 PRESCRIPTION_ALREADY_ACTIVE(409)이고, 처방은 바뀌지 않는다.
        - 가족 id, 반려동물 id, 처방 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> reactivatePrescription(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "반려동물 id", example = "7") Long petId,
        @Parameter(description = "처방 id", example = "10") Long prescriptionId
    );

}
