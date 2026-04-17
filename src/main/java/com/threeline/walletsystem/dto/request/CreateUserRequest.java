package com.threeline.walletsystem.dto.request;

public record CreateUserRequest(
        String name,
        String email
) {
}
