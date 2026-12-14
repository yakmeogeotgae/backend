package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.presentation.dto.DoseResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Dose", description = "복용")
public abstract class DoseControllerDocs {

    @Operation(summary = "복용 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 그 날짜 복용을 본다. 가족의 구성원이면 가족장이 아니어도 한다.
        날짜(`date`)가 없으면 오늘이고, 그 날짜 0시부터 다음 날 0시 전까지가 예정 시각인 복용이 있다. 반려동물(`petId`)이 없으면 가족과 함께 있는 모든 반려동물의 복용이고, 별로 보낸 반려동물의 복용은 없다. 반려동물을 고르면 별로 보낸 반려동물이어도 그 반려동물의 복용만 있다.
        두 반려동물에게 같은 약을 걸었으면 복용은 반려동물마다 따로 있다. 종료한 처방의 복용은 있고, 삭제한 처방의 복용은 없다. 복용은 예정 시각이 이른 것부터 있다.
        상태(`progressStatus`)는 분 단위로 보아 예정 시각에서 1시간 0분까지 PENDING이고, 1시간 1분부터 MISSED다. 앞날에는 복용이 아직 없다. 나눠 주지 않고 한 번에 모두 준다. 복용이 없으면 빈 목록이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 고른 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id, `petId`가 숫자가 아니거나 `date`가 `YYYY-MM-DD` 형식이 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<DoseResponse>> findDoses(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "고른 반려동물의 id. 없으면 가족과 함께 있는 모든 반려동물이다", example = "7") Long petId,
        @Parameter(description = "볼 날짜. YYYY-MM-DD 형식이다. 없으면 오늘이다", example = "2026-12-14") LocalDate date
    );

}
