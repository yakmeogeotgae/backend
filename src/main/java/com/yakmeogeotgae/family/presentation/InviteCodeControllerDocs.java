package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.dto.request.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.dto.response.InviteCodeResponse;
import com.yakmeogeotgae.family.dto.response.InvitedFamilyResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "InviteCode", description = "초대 코드")
public abstract class InviteCodeControllerDocs {

    @Operation(summary = "초대 코드 만들기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 초대 코드를 만든다. 가족장만 한다.
        코드는 영문 대문자와 숫자로 된 6자리이고, 만든 시각의 24시간 뒤(`expiresAt`)부터 쓸 수 없다.
        초대 코드가 이미 있는 가족에서는 다시 발급이다. 이전 코드는 쓸 수 없다.

        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InviteCodeResponse> issueInviteCode(Long memberId, Long familyId);

    @Operation(summary = "초대 코드 보기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 쓸 수 있는 초대 코드를 본다. 가족장만 한다.
        쓸 수 있는 코드는 많아야 하나다. 초대 코드를 만든 적이 없거나 만료됐으면 `data`가 `null`이다.

        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InviteCodeResponse> findInviteCode(Long memberId, Long familyId);

    @Operation(summary = "초대 코드의 가족 확인", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 입력한 초대 코드의 가족을 확인한다.
        가족 id와 이름, 그 회원이 이미 구성원인지(`joined`)를 알려 준다. 확인한 것만으로는 참여하지 않는다.
        코드는 대문자와 소문자를 구분하지 않는다.
        최근 10분 안에 코드를 5번 틀린 회원은 10분 동안 입력이 막힌다. 틀린 횟수는 가족 참여와 합쳐 센다.

        - 다섯 번째로 틀렸거나 이미 막혀 있으면 FAMILY_INVITE_ATTEMPT_LIMITED(429)다. `error.data.blockedUntil`이 다시 입력할 수 있는 시각이다.
        - 어느 가족의 코드도 아니거나, 만료됐거나, 다시 발급하기 전의 코드거나, 삭제된 가족의 코드면 DEFAULT_NOT_FOUND(404)다.
        - 요청한 회원이 코드의 가족에서 차단됐으면 FAMILY_BANNED(403)다.
        - `code`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InvitedFamilyResponse> findInvitedFamily(Long memberId, InviteCodeCheckRequest request);

}
