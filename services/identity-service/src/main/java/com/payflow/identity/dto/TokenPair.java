package com.payflow.identity.dto;

public record TokenPair(
        String accessToken,
        String refreshToken
) {
}