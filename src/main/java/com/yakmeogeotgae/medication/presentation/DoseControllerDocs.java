package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.presentation.dto.DoseMarkResponse;
import com.yakmeogeotgae.medication.presentation.dto.DoseRecordCreateRequest;
import com.yakmeogeotgae.medication.presentation.dto.DoseRecordResponse;
import com.yakmeogeotgae.medication.presentation.dto.DoseResponse;
import com.yakmeogeotgae.medication.presentation.dto.DoseSkipRequest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Tag(name = "Dose", description = "복용")
public abstract class DoseControllerDocs {

    @Operation(summary = "복용 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 그 날짜 복용을 본다. 가족의 구성원이면 가족장이 아니어도 한다.
        날짜(`date`)가 없으면 오늘이고, 그 날짜 0시부터 다음 날 0시 전까지가 예정 시각인 복용이 있다. 반려동물(`petId`)이 없으면 가족과 함께 있는 모든 반려동물의 복용이고, 별로 보낸 반려동물의 복용은 없다. 반려동물을 고르면 별로 보낸 반려동물이어도 그 반려동물의 복용만 있다.
        두 반려동물에게 같은 약을 걸었으면 복용은 반려동물마다 따로 있다. 종료한 처방의 복용도 있지만 처방을 종료할 때 삭제한 복용은 없고, 삭제한 처방의 복용도 없다. 복용은 예정 시각이 이른 것부터 있다.
        상태(`progressStatus`)는 먹임을 기록했으면 예정 시각에서 지난 시간과 관계없이 GIVEN이고, 건너뛰었으면 SKIPPED다. 기록이 없으면 분 단위로 보아 예정 시각에서 1시간 0분까지 PENDING이고, 1시간 1분부터 MISSED다.
        기록이 있는 복용에는 기록(`record`)이 있고, 건너뛴 기록에 사유를 적었으면 사유(`reason`)가 있다. 누른 사람은 그 회원의 id(`memberId`)와 지금 닉네임과 프로필 아이콘이다. 앱은 `memberId`로 내가 남긴 기록인지 안다. 누른 사람이 가족을 나갔어도 같고, 탈퇴했으면 닉네임이 `탈퇴한 회원`이고 회원 id와 프로필 아이콘이 없다.
        앞날에는 복용이 아직 없다. 나눠 주지 않고 한 번에 모두 준다. 복용이 없으면 빈 목록이다.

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

    @Operation(summary = "복용 달력", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 한 달 표시를 본다. 가족의 구성원이면 가족장이 아니어도 한다.
        달(`month`)이 없으면 이번 달이다. 그 달 1일 0시부터 다음 달 1일 0시 전까지의 날 가운데 표시가 있는 날만 날짜가 이른 것부터 있다. 반려동물(`petId`)이 없으면 가족과 함께 있는 모든 반려동물의 복용이고, 별로 보낸 반려동물의 복용은 들어가지 않는다. 반려동물을 고르면 별로 보낸 반려동물이어도 그 반려동물의 복용만으로 정한다.
        그날의 복용에 놓침이 하나라도 있으면 MISSED이고, 모두 먹였거나 건너뛰었으면 COMPLETED다. 놓침 없이 아직 먹이지 않음이 있는 날과 복용이 없는 날은 없다. 종료한 처방의 복용은 들어가고, 삭제한 처방의 복용은 들어가지 않는다. 나눠 주지 않고 한 번에 모두 준다. 표시가 있는 날이 없으면 빈 목록이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 고른 반려동물이 없거나 삭제됐거나 다른 가족의 반려동물이면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id, `petId`가 숫자가 아니거나 `month`가 `YYYY-MM` 형식이 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<DoseMarkResponse>> findDoseMarks(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "고른 반려동물의 id. 없으면 가족과 함께 있는 모든 반려동물이다", example = "7") Long petId,
        @Parameter(description = "볼 달. YYYY-MM 형식이다. 없으면 이번 달이다", example = "2026-12") YearMonth month
    );

    @Operation(summary = "먹임 기록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 복용(`doseId`)에 먹였다고 기록한다. 가족의 구성원이면 직접 먹이지 않았어도 기록한다.
        누른 사람은 요청한 회원이고, 누른 시각은 서버가 요청을 받은 시각이다. 처방이 종료됐거나 반려동물을 별로 보냈어도 그 복용에 기록한다.
        기록은 예정 시각 1시간 전부터 예정한 날의 다음 날 0시 전까지 한다. 예정 시각 1시간 전이 앞날이면 예정한 날의 0시부터 한다.

        - 예정 시각 1시간 전보다 이르거나 예정한 날의 0시보다 이르면 DOSE_RECORD_NOT_OPEN(409)이다.
        - 예정한 날의 다음 날 0시부터면 DOSE_RECORD_CLOSED(409)다. 기간 밖이면 그 복용에 기록이 있어도 기간의 오류다.
        - 그 복용에 기록이 이미 있으면 DOSE_ALREADY_RECORDED(409)이고, `error.data`는 먼저 한 기록이다. 모양은 성공 응답의 `data`와 같다. 기록한 회원이 다시 기록해도 같다. 먼저 한 것이 건너뛰기이면 `type`이 SKIPPED이고, 사유를 적었으면 `reason`이 있다.
        - 두 구성원이 같은 복용에 동시에 기록하면 하나만 기록되고, 다른 하나는 DOSE_ALREADY_RECORDED(409)다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이면 DEFAULT_NOT_FOUND(404)다.
        - `type`이 없거나 `null`이거나 GIVEN이 아니면 DEFAULT_VALIDATION_FAILED(400)이고, 기록은 생기지 않는다.
        - 가족 id, 복용 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<DoseRecordResponse> recordDose(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "복용 id", example = "101") Long doseId,
        DoseRecordCreateRequest request
    );

    @Operation(summary = "건너뛰기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 복용(`doseId`)을 일부러 먹이지 않고 건너뛴다. 가족의 구성원이면 가족장이 아니어도 한다.
        누른 사람은 요청한 회원이고, 누른 시각은 서버가 요청을 받은 시각이다. 사유(`reason`)는 선택이고 200자 이하이며, 보낸 그대로 남는다. 놓친 복용도 건너뛴다.
        건너뛰기는 예정한 날의 0시부터 다음 날 0시 전까지 한다. 응답의 모양은 먹임 기록과 같고, 사유를 적었으면 `reason`이 있다.

        - 예정한 날의 다음 날 0시부터면 DOSE_RECORD_CLOSED(409)다. 기간 밖이면 그 복용에 기록이 있어도 기간의 오류다.
        - 그 복용에 기록(먹임이나 건너뛰기)이 이미 있으면 DOSE_ALREADY_RECORDED(409)이고, `error.data`는 먼저 한 기록이다. 모양은 성공 응답의 `data`와 같다.
        - 두 구성원이 같은 복용에 동시에 기록하면 하나만 기록되고, 다른 하나는 DOSE_ALREADY_RECORDED(409)다.
        - `reason`이 200자를 넘으면 DEFAULT_VALIDATION_FAILED(400)이고, 기록은 생기지 않는다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id, 복용 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<DoseRecordResponse> skipDose(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "복용 id", example = "101") Long doseId,
        DoseSkipRequest request
    );

    @Operation(summary = "기록 취소", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 복용(`doseId`)에 자신이 남긴 기록을 취소한다. 먹임과 건너뛰기를 모두 이 경로로 취소한다. 요청 본문이 없다.
        취소는 예정한 날의 다음 날 0시 전까지 한다. 취소한 기록은 남지 않는다. 취소한 복용의 상태는 기록이 없는 복용과 같아, 예정 시각에서 1시간 0분까지 PENDING이고 1시간 1분부터 MISSED다.
        취소한 복용에는 예정한 날의 다음 날 0시 전까지 다시 먹임을 기록하거나 건너뛴다. 다른 구성원이 해도 같다.

        - 예정한 날의 다음 날 0시부터면 DOSE_RECORD_CLOSED(409)다. 다른 구성원이 남긴 기록이어도 이 오류가 먼저다.
        - 다른 구성원이 남긴 기록이면 DEFAULT_FORBIDDEN(403)이다. 가족장이어도 같다.
        - 그 복용에 기록이 없으면 DEFAULT_NOT_FOUND(404)다. 같은 기록을 두 번 취소해도 뒤의 요청은 이 오류다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id, 복용 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> cancelDoseRecord(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "복용 id", example = "101") Long doseId
    );

}
