package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.presentation.dto.AuthLoginRequest;
import com.yakmeogeotgae.auth.presentation.dto.LoginResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Auth", description = "로그인과 인증")
public abstract class AuthControllerDocs {

    @Operation(summary = "카카오로 로그인", description = """
        카카오의 액세스 토큰을 확인하고, 그 카카오 계정으로 가입한 회원의 기기 로그인을 시작해 서버의 토큰을 돌려준다.

        - 요청 값이 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있다.
        - 카카오가 토큰을 확인해 주지 않거나 앱 ID가 다르거나 토큰에 쓸 수 없는 문자가 있으면 DEFAULT_UNAUTHENTICATED(401)다.
        - 그 카카오 계정으로 가입한 회원이 없으면 MEMBER_NOT_SIGNED_UP(404)다. 앱은 가입 화면으로 보낸다.
        - 카카오가 3초 안에 답하지 않거나 연결하지 못하거나 오류로 답하면 AUTH_PROVIDER_UNAVAILABLE(503)다.
        """)
    public abstract ApiResponse<LoginResponse> login(AuthLoginRequest request);

}
