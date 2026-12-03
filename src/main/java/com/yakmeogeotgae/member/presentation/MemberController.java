package com.yakmeogeotgae.member.presentation;

import com.yakmeogeotgae.member.application.MemberService;
import com.yakmeogeotgae.member.presentation.dto.MemberResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthMember;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
class MemberController extends MemberControllerDocs {

    private final MemberService memberService;

    @Override
    @GetMapping("/me")
    public ApiResponse<MemberResponse> findMember(@AuthMember Long memberId) {
        return ApiResponse.success(MemberResponse.from(memberService.findMember(memberId)));
    }

}
