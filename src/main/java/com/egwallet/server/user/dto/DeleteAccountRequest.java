package com.egwallet.server.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DeleteAccountRequest {
    @NotBlank(message = "Le mot de passe est obligatoire")
    private String password;
}
