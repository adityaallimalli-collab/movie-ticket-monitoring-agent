package com.adity.movietickets.dto;

import com.adity.movietickets.entity.User;

public record UserProfileResponse(
        Long id,
        String name,
        String email,
        String telegramChatId
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getTelegramChatId()
        );
    }
}
