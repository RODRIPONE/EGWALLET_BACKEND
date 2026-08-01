package com.egwallet.server.user.service;

import com.egwallet.server.auth.repository.RefreshTokenRepository;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.subscription.repository.SubscriptionRepository;
import com.egwallet.server.user.dto.*;
import com.egwallet.server.user.entity.DeviceToken;
import com.egwallet.server.user.entity.User;
import com.egwallet.server.user.repository.DeviceTokenRepository;
import com.egwallet.server.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    // ── GET PROFIL par email (utilisé par le controller) ─────────────────────
    @Transactional(readOnly = true)
    public Long getProfile(String email) {
        return userRepository.findByEmailAndDeletedAtIsNull(email)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
    }

    @Transactional(readOnly = true)
    public UserDto getProfile(Long userId) {
        User user = findUserById(userId);
        String plan = getPlan(userId);
        return toDto(user, plan);
    }

    // ── UPDATE PROFIL ─────────────────────────────────────────────────────────
    @Transactional
    public UserDto updateProfile(Long userId, UpdateProfileRequest request) {
        User user = findUserById(userId);
        if (request.getFirstName() != null) user.setFirstName(request.getFirstName());
        if (request.getLastName()  != null) user.setLastName(request.getLastName());
        if (request.getPhone()     != null) user.setPhone(request.getPhone());
        if (request.getLanguage()  != null) user.setLanguage(request.getLanguage());
        if (request.getTheme()     != null) user.setTheme(request.getTheme());
        user = userRepository.save(user);
        return toDto(user, getPlan(userId));
    }

    // ── CHANGE PASSWORD ───────────────────────────────────────────────────────
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Les mots de passe ne correspondent pas", "VALIDATION_ERROR");
        }
        User user = findUserById(userId);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Mot de passe actuel incorrect", "WRONG_PASSWORD");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(userId);
        log.info("Mot de passe changé pour userId={}", userId);
    }

    // ── DELETE ACCOUNT ────────────────────────────────────────────────────────
    @Transactional
    public void deleteAccount(Long userId, DeleteAccountRequest request) {
        User user = findUserById(userId);
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Mot de passe incorrect", "WRONG_PASSWORD");
        }
        user.setDeletedAt(LocalDateTime.now());
        user.setActive(false);
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(userId);
        log.info("Compte supprimé pour userId={}", userId);
    }

    // ── DEVICE TOKEN (FCM) ────────────────────────────────────────────────────
    @Transactional
    public void registerDeviceToken(Long userId, DeviceTokenRequest request) {
        User user = findUserById(userId);
        deviceTokenRepository.findByUserIdAndFcmToken(userId, request.getFcmToken())
                .ifPresentOrElse(
                        existing -> {
                            existing.setDeviceType(request.getDeviceType());
                            deviceTokenRepository.save(existing);
                        },
                        () -> deviceTokenRepository.save(DeviceToken.builder()
                                .user(user)
                                .fcmToken(request.getFcmToken())
                                .deviceType(request.getDeviceType())
                                .build())
                );
    }

    @Transactional
    public void removeDeviceToken(Long userId, String fcmToken) {
        deviceTokenRepository.deleteByUserIdAndFcmToken(userId, fcmToken);
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    public User findUserById(Long userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
    }

    public User findUserByEmail(String email) {
        return userRepository.findByEmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
    }

    private String getPlan(Long userId) {
        return subscriptionRepository.findByUserId(userId)
                .map(s -> s.getPlan().name())
                .orElse("FREE");
    }

    public static UserDto toDto(User user, String plan) {
        return UserDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .currency(user.getCurrency())
                .language(user.getLanguage())
                .theme(user.getTheme())
                .role(user.getRole().name())
                .plan(plan)
                .createdAt(user.getCreatedAt())
                .build();
    }
}
