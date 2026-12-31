package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.dto.request.AuthLoginRequest;
import com.yakmeogeotgae.auth.dto.request.AuthLogoutRequest;
import com.yakmeogeotgae.auth.dto.request.AuthReissueRequest;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Auth", description = "로그인과 인증")
public abstract class AuthControllerDocs {

    @Operation(summary = "소셜 계정으로 로그인", description = """
        카카오의 액세스 토큰이나 Apple의 ID 토큰을 확인하고, 그 소셜 계정으로 가입한 회원에게 서버의 토큰을 발급해 돌려준다.

        - 요청 값이 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있다.
        - provider가 받는 값이 아니면 그 필드 하나만 DEFAULT_VALIDATION_FAILED(400)로 알린다. 다른 필드의 검사 결과는 없다.
        - provider가 APPLE인데 nonce가 없거나 공백뿐이면 DEFAULT_VALIDATION_FAILED(400)다. 다른 필드도 규칙에 맞지 않으면 그 필드를 먼저 알린다.
        - 제공자가 토큰을 확인해 주지 않으면 DEFAULT_UNAUTHENTICATED(401)다. 카카오는 토큰이 유효하지 않거나 앱 ID가 다르거나 토큰에 쓸 수 없는 문자가 있을 때,
          Apple은 서명, 발급자, 대상(앱 ID), 만료를 확인하지 못하거나 sub가 없거나 nonce가 ID 토큰의 것과 맞지 않을 때다.
        - 그 소셜 계정으로 가입한 회원이 없으면 MEMBER_NOT_SIGNED_UP(404)다. 앱은 가입 화면으로 보낸다.
        - 제공자가 3초 안에 답하지 않거나 연결하지 못하거나 오류로 답하거나, Apple의 공개 키 목록을 읽지 못하면 AUTH_PROVIDER_UNAVAILABLE(503)다.
        """)
    public abstract ApiResponse<TokenResponse> login(AuthLoginRequest request);

    @Operation(summary = "토큰 재발급", description = """
        리프레시 토큰으로 액세스 토큰과 리프레시 토큰을 새로 받는다. 액세스 토큰은 필요 없다. 보낸 리프레시 토큰은 더 쓰지 못하므로 앱은 새 것을 저장한다.

        - refreshToken이 없거나 공백뿐이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 리프레시 토큰이 아니거나, 만료됐거나, 이미 교체했거나, 로그아웃하거나 탈퇴로 해지한 것이면 DEFAULT_UNAUTHENTICATED(401)다. 앱은 로그인 화면으로 보낸다.
        - 같은 리프레시 토큰의 요청 둘이 겹치면 하나만 성공한다. 다른 하나는 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<TokenResponse> reissue(AuthReissueRequest request);

    @Operation(summary = "로그아웃", description = """
        보낸 리프레시 토큰의 기기만 로그아웃한다. 액세스 토큰은 필요 없다. 지금의 리프레시 토큰이나 직전의 것을 보낸다. 만료됐어도 로그아웃한다.
        이미 발급한 액세스 토큰은 만료까지 통과하므로 앱은 토큰을 지운다.

        - refreshToken이 없거나 공백뿐이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 맞는 로그인이 없어도 성공으로 답한다.
        """)
    public abstract ApiResponse<Void> logout(AuthLogoutRequest request);

}
