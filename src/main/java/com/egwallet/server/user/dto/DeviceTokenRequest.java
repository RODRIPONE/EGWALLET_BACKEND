package com.egwallet.server.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DeviceTokenRequest {
    @NotBlank(message = "Le token FCM est obligatoire")
    private String fcmToken;

    @Pattern(regexp = "^(ANDROID|IOS)$", message = "Type de device invalide")
    private String deviceType = "ANDROID";
}
