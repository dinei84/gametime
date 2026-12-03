package com.gametime.modules.user.dto;

import com.gametime.modules.user.entity.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Um filho como o pai o vê. Nunca carrega o hash da senha. */
public record ChildResponse(
        UUID id,
        String name,
        String username,
        LocalDate birthDate,
        int balanceMinutes,
        boolean active,
        LocalDateTime createdAt) {

    public static ChildResponse from(User user) {
        return new ChildResponse(
                user.getId(),
                user.getName(),
                user.getUsername(),
                user.getBirthDate(),
                user.getBalanceMinutes(),
                user.isActive(),
                user.getCreatedAt());
    }
}
