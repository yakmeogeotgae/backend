package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.dto.request.AuthLoginRequest;
import com.yakmeogeotgae.auth.dto.request.AuthLogoutRequest;
import com.yakmeogeotgae.auth.dto.request.AuthReissueRequest;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
class AuthController extends AuthControllerDocs {

    private final AuthService authService;

    @Override
    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody AuthLoginRequest request) {
        TokenResponse tokens = authService.login(request.toLoginCredential());

        return ApiResponse.success(tokens);
    }

    @Override
    @PostMapping("/reissue")
    public ApiResponse<TokenResponse> reissue(@Valid @RequestBody AuthReissueRequest request) {
        TokenResponse tokens = authService.reissue(request.toReissueRefreshToken());

        return ApiResponse.success(tokens);
    }

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody AuthLogoutRequest request) {
        authService.logout(request.toLogoutRefreshToken());

        return ApiResponse.success();
    }

}
