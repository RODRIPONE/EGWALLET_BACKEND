package com.egwallet.server.user.controller;

import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.user.dto.*;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getProfile(
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        return ResponseEntity.ok(ApiResponse.success("Profil récupéré",
                userService.getProfile(userId)));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> updateProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UpdateProfileRequest request) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        return ResponseEntity.ok(ApiResponse.success("Profil mis à jour",
                userService.updateProfile(userId, request)));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChangePasswordRequest request) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        userService.changePassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Mot de passe modifié avec succès"));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> deleteAccount(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody DeleteAccountRequest request) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        userService.deleteAccount(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Compte supprimé avec succès"));
    }

    @PostMapping("/me/device-token")
    public ResponseEntity<ApiResponse<Void>> registerDeviceToken(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody DeviceTokenRequest request) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        userService.registerDeviceToken(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Token FCM enregistré"));
    }

    @DeleteMapping("/me/device-token")
    public ResponseEntity<ApiResponse<Void>> removeDeviceToken(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam String fcmToken) {
        Long userId = userService.findUserByEmail(userDetails.getUsername()).getId();
        userService.removeDeviceToken(userId, fcmToken);
        return ResponseEntity.ok(ApiResponse.success("Token FCM supprimé"));
    }
}
