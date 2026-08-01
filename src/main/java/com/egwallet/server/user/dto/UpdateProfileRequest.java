package com.egwallet.server.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {
    @Size(min = 2, max = 50, message = "Le prénom doit contenir entre 2 et 50 caractères")
    private String firstName;

    @Size(min = 2, max = 50, message = "Le nom doit contenir entre 2 et 50 caractères")
    private String lastName;

    @Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Format de téléphone invalide")
    private String phone;

    @Pattern(regexp = "^(fr|en)$", message = "Langue invalide (fr ou en)")
    private String language;

    @Pattern(regexp = "^(DARK|LIGHT|SYSTEM)$", message = "Thème invalide")
    private String theme;
}
