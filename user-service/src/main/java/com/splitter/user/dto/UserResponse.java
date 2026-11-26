package com.splitter.user.dto;

import com.splitter.user.entity.User;

import java.time.Instant;

public record UserResponse(Long id, String name, String email, Instant createdAt) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getCreatedAt());
    }
}
