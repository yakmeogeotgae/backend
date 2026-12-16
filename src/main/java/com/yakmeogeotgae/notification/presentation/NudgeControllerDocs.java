package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.dto.request.NudgeSendRequest;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Nudge", description = "잔소리")
public abstract class NudgeControllerDocs {

    @Operation(summary = "잔소리 보내기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 아직 처리하지 않은 복용(`doseId`)을 다른 구성원에게 재촉한다. 가족의 구성원이면 가족장이 아니어도 한다.
        고른 구성원이 로그인한 모든 기기로 푸시가 간다. 푸시의 `type`은 NUDGE이고, 제목은 `{가족 이름} · {보낸 사람의 닉네임}`, 본문은 고른 문구다. 데이터에 가족 id(`familyId`), 예정 시각(`scheduledAt`), 복용 id(`doseId`)가 있다.
        예정 시각부터 예정한 날의 다음 날 0시 전까지 보낸다. 놓친 복용에도 보낸다. 응답은 푸시가 도착했는지를 알려 주지 않는다.
        한 구성원은 한 가족에서 10분에 한 번만 잔소리를 받는다. 보낸 사람이나 복용이 달라도 같다. 다른 가족에서 받은 잔소리는 세지 않는다.

        여럿에 해당하면 위에 있는 오류로 응답한다.

        - `receiverIds`나 `phrase`가 없거나 비었거나, `receiverIds`에 `null`인 항목이 있거나, `phrase`가 정하지 않은 값이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이거나, 별로 보낸 반려동물의 복용이면 DEFAULT_NOT_FOUND(404)다.
        - 그 복용에 기록(먹임이나 건너뛰기)이 있으면 DOSE_ALREADY_RECORDED(409)이고, `error.data`는 먼저 한 기록이다. 모양은 먹임 기록의 성공 응답의 `data`와 같다.
        - 처방을 종료했으면 NUDGE_PRESCRIPTION_ENDED(409)다.
        - 예정 시각 전이면 NUDGE_NOT_OPEN(409)이다.
        - 예정한 날의 다음 날 0시부터면 NUDGE_CLOSED(409)다.
        - `receiverIds`에 요청한 회원이 있으면 DEFAULT_VALIDATION_FAILED(400)다.
        - `receiverIds`에 구성원이 아닌 회원이 있으면 DEFAULT_NOT_FOUND(404)다.
        - 받는 사람 중 잔소리를 받은 지 10분이 지나지 않은 구성원이 있으면 NUDGE_RECEIVER_WAITING(429)이고, 아무에게도 가지 않는다. `error.data`는 그 구성원의 목록이고, 저마다 회원 id(`memberId`), 닉네임(`nickname`), 다시 보낼 수 있는 시각(`availableAt`)이 있다. 두 구성원이 같은 구성원에게 동시에 보내도 하나만 가고, 다른 하나는 이 오류다.
        - 가족 id, 복용 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> sendNudge(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "복용 id", example = "41") Long doseId,
        NudgeSendRequest request
    );

    @Operation(summary = "잔소리 받을 사람 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)에서 잔소리를 받을 구성원을 본다. 가족의 구성원이면 가족장이 아니어도 한다.
        구성원마다 회원 id, 닉네임, 프로필 아이콘을 알려 준다. 요청한 회원은 목록에 없다. 다른 구성원이 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.
        이 가족에서 잔소리를 받은 지 10분이 지나지 않은 구성원에게는 다시 보낼 수 있는 시각(`availableAt`)이 있다. 없으면 지금 보낼 수 있다. 다른 가족에서 받은 잔소리는 세지 않는다.
        잔소리를 보낼 수 있는 복용인지는 확인하지 않는다. 목록을 본 뒤 다른 구성원이 먼저 보냈으면, 보낼 때 NUDGE_RECEIVER_WAITING(429)이다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 가족 id가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<ReceiverToNudge>> findReceivers(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

}
