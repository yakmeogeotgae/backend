package com.yakmeogeotgae.auth.presentation;

import com.yakmeogeotgae.auth.application.SignUpService;
import com.yakmeogeotgae.auth.application.dto.SignUpResult;
import com.yakmeogeotgae.auth.presentation.dto.MemberSignUpRequest;
import com.yakmeogeotgae.auth.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
class SignUpController extends SignUpControllerDocs {

    private final SignUpService signUpService;

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SignUpResponse> signUp(@Valid @RequestBody MemberSignUpRequest request) {
        SignUpResult result = signUpService.signUp(
            request.toNewSignUpConsent(),
            request.toNewSocialAccount(),
            request.toNewMemberProfile()
        );

        return ApiResponse.success(SignUpResponse.from(result));
    }

}
