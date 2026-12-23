package com.yakmeogeotgae.member.presentation;

import com.yakmeogeotgae.member.dto.request.MemberSignUpRequest;
import com.yakmeogeotgae.member.dto.request.MemberUpdateRequest;
import com.yakmeogeotgae.member.dto.request.MemberWithdrawRequest;
import com.yakmeogeotgae.member.dto.response.MemberResponse;
import com.yakmeogeotgae.member.dto.response.SignUpResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Member", description = "가입과 회원")
public abstract class MemberControllerDocs {

    @Operation(summary = "소셜 계정으로 가입", description = """
        카카오의 액세스 토큰이나 Apple의 ID 토큰을 확인하고 회원, 소셜 계정, 리프레시 토큰을 만든 뒤 서버의 토큰과 회원을 돌려준다.
        카카오와 Apple로 각각 가입하면 서로 다른 회원이다.

        - 요청 값이 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있다.
        - provider나 profileIcon이 받는 값이 아니면 그 필드 하나만 DEFAULT_VALIDATION_FAILED(400)로 알린다. 다른 필드의 검사 결과는 없다.
        - provider가 APPLE인데 nonce가 없거나 공백뿐이면 DEFAULT_VALIDATION_FAILED(400)다. 다른 필드도 규칙에 맞지 않으면 그 필드를 먼저 알린다.
        - 제공자가 토큰을 확인해 주지 않으면 DEFAULT_UNAUTHENTICATED(401)다. 카카오는 토큰이 유효하지 않거나 앱 ID가 다르거나 토큰에 쓸 수 없는 문자가 있을 때,
          Apple은 서명, 발급자, 대상(앱 ID), 만료를 확인하지 못하거나 sub가 없거나 nonce가 ID 토큰의 것과 맞지 않을 때다.
        - 이미 가입한 소셜 계정이면 MEMBER_ALREADY_SIGNED_UP(409)다.
        - 제공자가 3초 안에 답하지 않거나 연결하지 못하거나 오류로 답하거나, Apple의 공개 키 목록을 읽지 못하면 AUTH_PROVIDER_UNAVAILABLE(503)다.
        """)
    public abstract ApiResponse<SignUpResponse> signUp(MemberSignUpRequest request);

    @Operation(summary = "내 정보 조회", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원의 닉네임과 프로필 아이콘을 돌려준다.

        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        - 토큰은 유효한데 그 회원이 없거나 탈퇴했으면 DEFAULT_NOT_FOUND(404)다.
        """)
    public abstract ApiResponse<MemberResponse> findMember(Long memberId);

    @Operation(summary = "내 정보 변경", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원의 닉네임과 프로필 아이콘을 바꾸고, 바뀐 내 정보를 돌려준다.
        바꾸지 않는 값도 함께 두 값을 모두 보낸다. 닉네임은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다.

        - 값이 없거나 `null`이거나 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 아무것도 바뀌지 않는다.
        - profileIcon이 받는 값이 아니면 그 필드 하나만 DEFAULT_VALIDATION_FAILED(400)로 알린다. 다른 필드의 검사 결과는 없다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        - 토큰은 유효한데 그 회원이 없거나 탈퇴했으면 DEFAULT_NOT_FOUND(404)다.
        """)
    public abstract ApiResponse<MemberResponse> updateMember(Long memberId, MemberUpdateRequest request);

    @Operation(summary = "회원 탈퇴", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원을 바로 탈퇴시킨다. 닉네임, 프로필 아이콘, 소셜 계정을 지우고
        모든 기기의 리프레시 토큰을 해지한다. 되돌릴 수 없다. 같은 소셜 계정으로 다시 가입하면 새 회원이다.
        이미 발급한 액세스 토큰은 만료까지 통과하므로 앱은 토큰을 지운다.

        회원은 속한 가족에서도 빠진다. 혼자인 가족은 가족 삭제 API처럼 그 가족의 기록까지 모두 지운다.
        다른 구성원이 있는 가족의 가족장은 그런 가족마다 nextLeaders의 항목 하나(familyId, memberId)를 담는다.

        본문과 필드는 모두 선택이다. Apple 회원이면 앱은 Apple 로그인을 한 번 더 해서 받은 인가 코드와 ID 토큰을 담는다. 서버는 탈퇴한 뒤 그 값으로 Apple 토큰을 해지한다.
        값이 없거나, 다른 Apple 계정의 값이거나, Apple이 실패해도 해지만 건너뛰고 탈퇴는 200이다.
        이 경우 응답이 Apple을 기다려 늦어진다.

        카카오 회원이면 서버는 탈퇴한 뒤 카카오 연결을 해제한다. 앱이 담을 값은 없다. 응답은 카카오를 최대 3초 기다리고, 해제하지 못해도 탈퇴는 200이다.

        - 다음 가족장이 필요한 가족을 담지 않았거나, 담은 회원이 자신이거나 그 가족의 구성원이 아니면 FAMILY_NEXT_LEADER_REQUIRED(409)다. 아무것도 바뀌지 않는다.
        - nextLeaders의 항목이 `null`이거나 항목에 familyId나 memberId가 없으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있다.
        - familyId나 memberId가 숫자가 아니면 DEFAULT_MALFORMED_REQUEST(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        - 토큰은 유효한데 그 회원이 없거나 이미 탈퇴했으면 DEFAULT_NOT_FOUND(404)다.
        """)
    public abstract ApiResponse<Void> withdraw(Long memberId, MemberWithdrawRequest request);

}
