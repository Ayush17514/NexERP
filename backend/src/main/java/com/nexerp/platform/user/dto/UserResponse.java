package com.nexerp.platform.user.dto;

import com.nexerp.platform.user.entity.User;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record UserResponse(
    UUID id,
    UUID tenantId,
    String firstName,
    String lastName,
    String email,
    User.Status status,
    List<String> roles,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static UserResponse from(User user, List<String> roles) {
        return new UserResponse(
            user.getId(),
            user.getTenant().getId(),
            user.getFirstName(),
            user.getLastName(),
            user.getEmail(),
            user.getStatus(),
            roles,
            user.getCreatedAt(),
            user.getUpdatedAt()
        );
    }
}
