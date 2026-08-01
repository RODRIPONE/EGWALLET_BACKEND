package com.egwallet.server.auth.service;

import com.egwallet.server.auth.dto.*;
import com.egwallet.server.auth.entity.OtpCode;
import com.egwallet.server.auth.entity.RefreshToken;
import com.egwallet.server.auth.repository.OtpCodeRepository;
import com.egwallet.server.auth.repository.RefreshTokenRepository;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.common.security.JwtService;
import com.egwallet.server.subscription.entity.Subscription;
import com.egwallet.server.subscription.repository.SubscriptionRepository;
import com.egwallet.server.common.enums.SubscriptionPlan;
import com.egwallet.server.common.enums.SubscriptionStatus;
import com.egwallet.server.user.entity.User;
import com.egwallet.server.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final OtpCodeRepository otpCodeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;

    @Value("${app.jwt.access-token-expiration}")
    private long accessTokenExpiration;

    @Value("${app.jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    @Value("${app.otp.expiration-minutes}")
    private int otpExpirationMinutes;

    @Value("${app.otp.max-attempts}")
    private int otpMaxAttempts;

    @Value("${app.otp.rate-limit-minutes}")
    private int otpRateLimitMinutes;

    @Value("${spring.mail.username}")
    private String mailFrom;

    // ── REGISTER ──────────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Validation mots de passe identiques
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException(
                    "Les mots de passe ne correspondent pas", "VALIDATION_ERROR");
        }

        // Vérification unicité email
        if (userRepository.existsByEmail(request.getEmail().toLowerCase())) {
            throw new ConflictException(
                    "Cet email est déjà utilisé", "EMAIL_ALREADY_EXISTS");
        }

        // Création de l'utilisateur
        User user = User.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail().toLowerCase())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .build();
        user = userRepository.save(user);

        // Création de l'abonnement FREE par défaut
        Subscription subscription = Subscription.builder()
                .user(user)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        subscriptionRepository.save(subscription);

        log.info("Nouvel utilisateur enregistré : {}", user.getEmail());

        return buildAuthResponse(user);
    }

    // ── LOGIN ─────────────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailAndDeletedAtIsNull(request.getEmail().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException(
                        "Email ou mot de passe incorrect", "INVALID_CREDENTIALS"));

        if (!user.isActive()) {
            throw new ForbiddenException("Compte désactivé", "ACCOUNT_DISABLED");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException(
                    "Email ou mot de passe incorrect", "INVALID_CREDENTIALS");
        }

        log.info("Connexion réussie : {}", user.getEmail());
        return buildAuthResponse(user);
    }

    // ── REFRESH TOKEN ─────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse.UserInfo refreshToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new UnauthorizedException(
                        "Refresh token invalide", "INVALID_REFRESH_TOKEN"));

        if (!refreshToken.isValid()) {
            throw new UnauthorizedException(
                    "Refresh token expiré ou révoqué", "INVALID_REFRESH_TOKEN");
        }

        User user = refreshToken.getUser();
        String newAccessToken = jwtService.generateAccessToken(user.getEmail());

        return AuthResponse.UserInfo.builder()
                .id(user.getId())
                .email(user.getEmail())
                .build();
    }

    public String generateNewAccessToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new UnauthorizedException(
                        "Refresh token invalide", "INVALID_REFRESH_TOKEN"));

        if (!refreshToken.isValid()) {
            throw new UnauthorizedException(
                    "Refresh token expiré ou révoqué", "INVALID_REFRESH_TOKEN");
        }

        return jwtService.generateAccessToken(refreshToken.getUser().getEmail());
    }

    // ── LOGOUT ────────────────────────────────────────────────────────────────

    @Transactional
    public void logout(LogoutRequest request) {
        refreshTokenRepository.findByToken(request.getRefreshToken())
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                });
    }

    // ── FORGOT PASSWORD ───────────────────────────────────────────────────────

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().toLowerCase();

        // Rate limiting : max N tentatives par X minutes
        LocalDateTime since = LocalDateTime.now().minusMinutes(otpRateLimitMinutes);
        long recentAttempts = otpCodeRepository.countRecentByEmail(email, since);
        if (recentAttempts >= otpMaxAttempts) {
            throw new BusinessException(
                    "Trop de tentatives. Réessayez dans " + otpRateLimitMinutes + " minutes.",
                    "TOO_MANY_REQUESTS",
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
            );
        }

        // On répond toujours 200 même si l'email n'existe pas (sécurité)
        boolean userExists = userRepository.findByEmailAndDeletedAtIsNull(email).isPresent();
        if (!userExists) {
            log.warn("Tentative reset sur email inexistant : {}", email);
            return;
        }

        // Invalider les anciens OTPs
        otpCodeRepository.invalidateAllByEmail(email);

        // Générer et sauvegarder le nouvel OTP
        String code = generateOtpCode();
        OtpCode otpCode = OtpCode.builder()
                .email(email)
                .code(code)
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpirationMinutes))
                .build();
        otpCodeRepository.save(otpCode);

        // Envoyer l'email
        sendOtpEmail(email, code);
        log.info("OTP envoyé à {}", maskEmail(email));
    }

    // ── VERIFY OTP ────────────────────────────────────────────────────────────

    @Transactional
    public String verifyOtp(VerifyOtpRequest request) {
        String email = request.getEmail().toLowerCase();

        OtpCode otpCode = otpCodeRepository
                .findTopByEmailAndUsedFalseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new BadRequestException(
                        "Code OTP invalide ou introuvable", "INVALID_OTP"));

        if (otpCode.isExpired()) {
            throw new BusinessException(
                    "Code OTP expiré", "OTP_EXPIRED",
                    org.springframework.http.HttpStatus.GONE);
        }

        if (!otpCode.getCode().equals(request.getOtp())) {
            throw new BadRequestException("Code OTP incorrect", "INVALID_OTP");
        }

        // Marquer comme utilisé
        otpCode.setUsed(true);
        otpCodeRepository.save(otpCode);

        // Générer le reset token (JWT courte durée)
        return jwtService.generateResetToken(email);
    }

    // ── RESET PASSWORD ────────────────────────────────────────────────────────

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        // Validation mots de passe identiques
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException(
                    "Les mots de passe ne correspondent pas", "VALIDATION_ERROR");
        }

        // Valider le reset token
        String resetToken = request.getResetToken();
        if (jwtService.isTokenExpired(resetToken)) {
            throw new BusinessException(
                    "Token de réinitialisation expiré", "RESET_TOKEN_EXPIRED",
                    org.springframework.http.HttpStatus.GONE);
        }

        if (!jwtService.isResetToken(resetToken)) {
            throw new BadRequestException("Token invalide", "INVALID_TOKEN");
        }

        String email = jwtService.extractEmail(resetToken);
        User user = userRepository.findByEmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        // Mettre à jour le mot de passe
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Révoquer tous les refresh tokens existants
        refreshTokenRepository.revokeAllByUserId(user.getId());

        log.info("Mot de passe réinitialisé pour : {}", email);
    }

    // ── UTILITAIRES PRIVÉS ────────────────────────────────────────────────────

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateAccessToken(user.getEmail());
        String refreshToken = generateAndSaveRefreshToken(user);

        // Récupérer le plan de l'abonnement
        String plan = subscriptionRepository.findByUserId(user.getId())
                .map(s -> s.getPlan().name())
                .orElse("FREE");

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(accessTokenExpiration / 1000)
                .user(AuthResponse.UserInfo.builder()
                        .id(user.getId())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .avatarUrl(user.getAvatarUrl())
                        .role(user.getRole().name())
                        .plan(plan)
                        .currency(user.getCurrency())
                        .language(user.getLanguage())
                        .theme(user.getTheme())
                        .build())
                .build();
    }

    private String generateAndSaveRefreshToken(User user) {
        String token = UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(token)
                .expiresAt(LocalDateTime.now().plusSeconds(refreshTokenExpiration / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return token;
    }

    private String generateOtpCode() {
        return String.format("%06d", new Random().nextInt(999999));
    }

    private void sendOtpEmail(String email, String code) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(email);
            message.setSubject("EGWallet — Code de réinitialisation");
            message.setText(
                    "Votre code de réinitialisation EGWallet est : " + code +
                    "\n\nCe code est valable " + otpExpirationMinutes + " minutes." +
                    "\n\nSi vous n'avez pas demandé cette réinitialisation, ignorez cet email."
            );
            mailSender.send(message);
            log.info("Email OTP envoyé à {}", maskEmail(email));
        } catch (Exception e) {
            log.error("Erreur envoi email OTP à {} : {}", maskEmail(email), e.getMessage());
        }
    }

    private String maskEmail(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex <= 2) return email;
        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
