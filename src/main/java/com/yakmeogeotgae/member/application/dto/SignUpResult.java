package com.yakmeogeotgae.member.application.dto;

import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.domain.Member;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record SignUpResult(
    Member member,
    TokenResponse tokens
) {

    public static SignUpResult of(Member member, TokenResponse tokens) {
        return SignUpResult.builder()
            .member(member)
            .tokens(tokens)
            .build();
    }

}
