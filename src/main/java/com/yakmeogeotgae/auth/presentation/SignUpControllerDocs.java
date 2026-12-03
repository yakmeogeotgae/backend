package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.presentation.dto.MemberSignUpRequest;
import com.yakmeogeotgae.auth.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Member", description = "가입과 회원")
public abstract class SignUpControllerDocs {

    @Operation(summary = "카카오로 가입", description = """
        카카오의 액세스 토큰을 확인하고 회원, 소셜 계정, 리프레시 토큰을 만든 뒤 서버의 토큰과 회원을 돌려준다.

        - 요청 값이 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있다.
        - 카카오가 토큰을 확인해 주지 않거나 앱 ID가 다르거나 토큰에 쓸 수 없는 문자가 있으면 DEFAULT_UNAUTHENTICATED(401)다.
        - 이미 가입한 카카오 계정이면 MEMBER_ALREADY_SIGNED_UP(409)다.
        - 카카오가 3초 안에 답하지 않거나 연결하지 못하거나 오류로 답하면 AUTH_PROVIDER_UNAVAILABLE(503)다.
        """)
    public abstract ApiResponse<SignUpResponse> signUp(MemberSignUpRequest request);

}
