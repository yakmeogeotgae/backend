package com.yakmeogeotgae.family.fixture;

import com.yakmeogeotgae.family.domain.InviteCode;
import java.time.LocalDateTime;

public final class InviteCodeFixture {

    private Long familyId = 1L;
    private String code = "A1B2C3";
    private LocalDateTime issuedAt = LocalDateTime.now();

    private InviteCodeFixture() {
    }

    public static InviteCodeFixture inviteCode() {
        return new InviteCodeFixture();
    }

    public InviteCodeFixture familyId(Long familyId) {
        this.familyId = familyId;
        return this;
    }

    public InviteCodeFixture code(String code) {
        this.code = code;
        return this;
    }

    public InviteCodeFixture issuedAt(LocalDateTime issuedAt) {
        this.issuedAt = issuedAt;
        return this;
    }

    public InviteCode create() {
        return InviteCode.issue(familyId, code, issuedAt);
    }

}
