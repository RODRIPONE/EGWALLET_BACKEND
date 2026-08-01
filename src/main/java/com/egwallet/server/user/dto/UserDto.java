package com.egwallet.server.user.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class UserDto {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String avatarUrl;
    private String currency;
    private String language;
    private String theme;
    private String role;
    private String plan;
    private LocalDateTime createdAt;
}
