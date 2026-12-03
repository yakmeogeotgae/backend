package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.presentation.dto.AuthLoginRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthLogoutRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthReissueRequest;
import com.yakmeogeotgae.auth.presentation.dto.LoginResponse;
import com.yakmeogeotgae.auth.presentation.dto.ReissueResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
class AuthController extends AuthControllerDocs {

    private final AuthService authService;

    @Override
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody AuthLoginRequest request) {
        TokenResponse tokens = authService.login(request.toLoginCredential());

        return ApiResponse.success(LoginResponse.from(tokens));
    }

    @Override
    @PostMapping("/reissue")
    public ApiResponse<ReissueResponse> reissue(@Valid @RequestBody AuthReissueRequest request) {
        TokenResponse tokens = authService.reissue(request.toReissueRefreshToken());

        return ApiResponse.success(ReissueResponse.from(tokens));
    }

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody AuthLogoutRequest request) {
        authService.logout(request.toLogoutRefreshToken());

        return ApiResponse.success();
    }

}
