package com.yakmeogeotgae.member.presentation;

import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.presentation.dto.MemberResponse;
import com.yakmeogeotgae.member.presentation.dto.MemberSignUpRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberUpdateRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import jakarta.validation.Valid;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
class MemberController extends MemberControllerDocs {

    private final MemberService memberService;

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SignUpResponse> signUp(@Valid @RequestBody MemberSignUpRequest request) {
        SignUpResult result = memberService.signUp(
            request.toNewSignUpConsent(),
            request.toNewSocialAccount(),
            request.toNewMemberProfile()
        );

        return ApiResponse.success(SignUpResponse.from(result));
    }

    @Override
    @GetMapping("/me")
    public ApiResponse<MemberResponse> findMember(@AuthMember Long memberId) {
        Member member = memberService.findMember(memberId);

        return ApiResponse.success(MemberResponse.from(member));
    }

    @Override
    @PatchMapping("/me")
    public ApiResponse<MemberResponse> updateMember(
        @AuthMember Long memberId,
        @Valid @RequestBody MemberUpdateRequest request
    ) {
        Member member = memberService.updateMember(memberId, request.toUpdateMemberProfile());

        return ApiResponse.success(MemberResponse.from(member));
    }

    @Override
    @DeleteMapping("/me")
    public ApiResponse<Void> withdraw(
        @AuthMember Long memberId,
        @Valid @RequestBody(required = false) MemberWithdrawRequest nullableRequest
    ) {
        MemberWithdrawRequest request = Objects.requireNonNullElseGet(nullableRequest, MemberWithdrawRequest::empty);
        memberService.withdraw(memberId, request.toChooseNextLeaders(), request.toRevokeAppleToken());

        return ApiResponse.success();
    }

}
