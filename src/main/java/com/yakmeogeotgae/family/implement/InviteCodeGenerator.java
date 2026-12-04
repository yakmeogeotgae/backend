package com.yakmeogeotgae.family.implement;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/** 초대 코드의 코드를 만든다. 영문 대문자와 숫자로 된 6자리다. 코드를 아는 사람이 가족에 참여하므로 추측하기 어려운 난수를 쓴다. */
@Component
public class InviteCodeGenerator {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int LENGTH = 6;

    private final RandomGenerator random;

    public InviteCodeGenerator() {
        this(new SecureRandom());
    }

    /** 테스트가 시드를 고정한 난수를 넘긴다. */
    InviteCodeGenerator(RandomGenerator random) {
        this.random = random;
    }

    public String generate() {
        StringBuilder code = new StringBuilder(LENGTH);

        for (int i = 0; i < LENGTH; i++) {
            code.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }

        return code.toString();
    }

}
