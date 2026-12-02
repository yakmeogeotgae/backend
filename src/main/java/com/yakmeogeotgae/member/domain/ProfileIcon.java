package com.yakmeogeotgae.member.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import java.util.Arrays;

/** 회원의 프로필 이미지로 쓰는 준비된 아이콘(MEM-11). 기획이 종류를 정하지 않아 값은 임시다. */
public enum ProfileIcon {

    ICON_1,
    ICON_2,
    ICON_3;

    public static ProfileIcon from(String code) {
        return Arrays.stream(values())
            .filter(icon -> icon.name().equals(code))
            .findFirst()
            .orElseThrow(() -> CustomException.validation("profileIcon", "준비된 아이콘 중에서 골라야 합니다."));
    }

}
