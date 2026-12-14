package com.yakmeogeotgae.pet.domain;

import java.time.LocalDateTime;

public record PetSentToStar(
    Long petId,
    LocalDateTime sentToStarAt
) {
}
