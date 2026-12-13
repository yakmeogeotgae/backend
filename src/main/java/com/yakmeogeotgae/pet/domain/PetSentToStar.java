package com.yakmeogeotgae.pet.domain;

import java.time.LocalDateTime;

/** 반려동물을 별로 보냈다(ADR-0021). */
public record PetSentToStar(
    Long petId,
    LocalDateTime sentToStarAt
) {
}
