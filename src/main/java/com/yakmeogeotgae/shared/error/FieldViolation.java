package com.yakmeogeotgae.shared.error;

public record FieldViolation(
    String field,
    String reason
) {

}
