package com.yakmeogeotgae.member.presentation;

import com.yakmeogeotgae.member.presentation.dto.MemberResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Member", description = "가입과 회원")
public abstract class MemberControllerDocs {

    @Operation(summary = "내 정보 조회", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원의 닉네임과 프로필 아이콘을 돌려준다.

        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        - 토큰은 유효한데 그 회원이 없거나 탈퇴했으면 DEFAULT_NOT_FOUND(404)다.
        """)
    public abstract ApiResponse<MemberResponse> findMember(Long memberId);

}
