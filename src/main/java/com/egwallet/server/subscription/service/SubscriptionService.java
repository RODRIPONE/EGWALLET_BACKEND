package com.egwallet.server.subscription.service;

import com.egwallet.server.common.enums.*;
import com.egwallet.server.common.exception.BadRequestException;
import com.egwallet.server.common.exception.BusinessException;
import com.egwallet.server.notification.service.NotificationService;
import com.egwallet.server.payment.service.CampayService;
import com.egwallet.server.payment.service.NotchPayService;
import com.egwallet.server.subscription.dto.*;
import com.egwallet.server.subscription.entity.PaymentTransaction;
import com.egwallet.server.subscription.entity.Subscription;
import com.egwallet.server.subscription.repository.PaymentTransactionRepository;
import com.egwallet.server.subscription.repository.SubscriptionRepository;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final UserService userService;
    private final NotificationService notificationService;
    private final CampayService campayService;
    private final NotchPayService notchPayService;

    @Value("${app.premium.price-monthly}")  private int priceMonthly;
    @Value("${app.premium.price-quarterly}") private int priceQuarterly;
    @Value("${app.premium.price-biannual}") private int priceBiannual;
    @Value("${app.premium.price-yearly}")   private int priceYearly;

    // ── CHECK PREMIUM ─────────────────────────────────────────────────────────
    public boolean isPremium(Long userId) {
        return subscriptionRepository.findByUserId(userId)
                .map(Subscription::isPremiumActive)
                .orElse(false);
    }

    // ── GET SUBSCRIPTION ──────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public SubscriptionDto getSubscription(Long userId) {
        Subscription sub = subscriptionRepository.findByUserId(userId)
                .orElseGet(() -> createFreeSubscription(userId));

        boolean isPremium = sub.isPremiumActive();

        return SubscriptionDto.builder()
                .plan(sub.getPlan())
                .status(sub.getStatus())
                .startDate(sub.getStartDate())
                .endDate(sub.getEndDate())
                .daysRemaining(isPremium ? sub.getDaysRemaining() : null)
                .features(Map.of(
                        "maxGoals",          isPremium ? -1 : 3,
                        "pdfReports",        isPremium,
                        "aiCoach",           isPremium,
                        "advancedAlerts",    isPremium,
                        "recurringExpenses", isPremium
                ))
                .build();
    }

    // ── INITIATE PAYMENT ──────────────────────────────────────────────────────
    @Transactional
    public Map<String, Object> initiatePayment(Long userId, InitiatePaymentRequest request) {
        // Vérifier cohérence gateway/operator
        if (PaymentGateway.CAMPAY.equals(request.getGateway())
                && !PaymentOperator.ORANGE.equals(request.getOperator())) {
            throw new BadRequestException(
                    "Campay supporte uniquement Orange Money", "GATEWAY_OPERATOR_MISMATCH");
        }

        BigDecimal amount = BigDecimal.valueOf(getPrice(request.getDurationMonths()));
        var user = userService.findUserById(userId);
        var subscription = subscriptionRepository.findByUserId(userId)
                .orElseGet(() -> createFreeSubscription(userId));

        // Créer la transaction PENDING en base
        PaymentTransaction payment = PaymentTransaction.builder()
                .user(user).subscription(subscription)
                .gateway(request.getGateway()).amount(amount)
                .phone(request.getPhone()).operator(request.getOperator())
                .durationMonths(request.getDurationMonths())
                .status(PaymentStatus.PENDING).build();
        payment = paymentTransactionRepository.save(payment);

        // Appel HTTP vers la passerelle
        String description = "Abonnement EGWallet Premium " + request.getDurationMonths()
                + " mois — " + amount.toPlainString() + " FCFA";

        try {
            if (PaymentGateway.CAMPAY.equals(request.getGateway())) {
                return callCampay(payment, request, description);
            } else {
                return callNotchPay(payment, request, description);
            }
        } catch (Exception e) {
            // Marquer la transaction comme échouée si la passerelle ne répond pas
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Passerelle indisponible : " + e.getMessage());
            paymentTransactionRepository.save(payment);
            throw new BusinessException(
                    "Service de paiement indisponible. Réessayez dans quelques minutes.",
                    "GATEWAY_UNAVAILABLE", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private Map<String, Object> callCampay(PaymentTransaction payment,
                                             InitiatePaymentRequest request,
                                             String description) {
        CampayService.CampayCollectResponse response = campayService.collect(
                request.getPhone(), payment.getAmount(),
                description, payment.getId());

        // Sauvegarder la référence Campay
        if (response != null && response.getReference() != null) {
            payment.setGatewayReference(response.getReference());
            paymentTransactionRepository.save(payment);
        }

        log.info("Campay initié : paymentId={}, campayRef={}",
                payment.getId(), response != null ? response.getReference() : "null");

        return Map.of(
                "paymentTransactionId", payment.getId(),
                "gateway",    "CAMPAY",
                "amount",     payment.getAmount(),
                "phone",      request.getPhone(),
                "operator",   "ORANGE",
                "status",     "PENDING",
                "ussdCode",   response != null && response.getUssdCode() != null
                              ? response.getUssdCode() : "#150*4*2#",
                "message",    "Composez le code USSD sur votre téléphone pour confirmer"
        );
    }

    private Map<String, Object> callNotchPay(PaymentTransaction payment,
                                               InitiatePaymentRequest request,
                                               String description) {
        String channel = NotchPayService.toChannel(request.getOperator().name());

        NotchPayService.NotchPayInitResponse response = notchPayService.initiatePayment(
                request.getPhone(), payment.getAmount(),
                description, channel, payment.getId());

        // Sauvegarder la référence NotchPay
        if (response != null && response.getReference() != null) {
            payment.setGatewayReference(response.getReference());
            paymentTransactionRepository.save(payment);
        }

        log.info("NotchPay initié : paymentId={}, ref={}",
                payment.getId(), response != null ? response.getReference() : "null");

        return Map.of(
                "paymentTransactionId", payment.getId(),
                "gateway",    "NOTCHPAY",
                "amount",     payment.getAmount(),
                "phone",      request.getPhone(),
                "operator",   request.getOperator().name(),
                "status",     "PENDING",
                "message",    "Une notification va vous être envoyée pour confirmer le paiement"
        );
    }

    // ── CONFIRM PAYMENT (appelé par webhook) ──────────────────────────────────
    @Transactional
    public void confirmPayment(Long paymentTransactionId, String gatewayReference) {
        PaymentTransaction payment = paymentTransactionRepository.findById(paymentTransactionId)
                .orElseThrow(() -> new BusinessException(
                        "Transaction introuvable", "TRANSACTION_NOT_FOUND", HttpStatus.NOT_FOUND));

        // Idempotence : ignorer si déjà traité
        if (PaymentStatus.SUCCESS.equals(payment.getStatus())) {
            log.warn("Webhook reçu pour transaction déjà traitée : {}", paymentTransactionId);
            return;
        }

        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setGatewayReference(gatewayReference);
        paymentTransactionRepository.save(payment);

        // Activer ou prolonger le Premium
        Subscription sub = payment.getSubscription();
        LocalDate today = LocalDate.now();
        LocalDate startDate = today;
        LocalDate endDate = (sub.getEndDate() != null && sub.getEndDate().isAfter(today))
                ? sub.getEndDate().plusMonths(payment.getDurationMonths())
                : today.plusMonths(payment.getDurationMonths());

        sub.setPlan(SubscriptionPlan.PREMIUM);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setStartDate(startDate);
        sub.setEndDate(endDate);
        subscriptionRepository.save(sub);

        String endDateStr = endDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        notificationService.createPaymentSuccess(payment.getUser().getId(), endDateStr);

        log.info("Premium activé : userId={}, endDate={}", payment.getUser().getId(), endDate);
    }

    // ── FAIL PAYMENT (appelé par webhook) ─────────────────────────────────────
    @Transactional
    public void failPayment(Long paymentTransactionId, String reason) {
        paymentTransactionRepository.findById(paymentTransactionId).ifPresent(payment -> {
            if (!PaymentStatus.SUCCESS.equals(payment.getStatus())) {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason(reason);
                paymentTransactionRepository.save(payment);
                log.info("Paiement échoué : paymentId={}, reason={}", paymentTransactionId, reason);
            }
        });
    }

    // ── GET PAYMENT STATUS ────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public Map<String, Object> getPaymentStatus(Long userId, Long paymentId) {
        PaymentTransaction payment = paymentTransactionRepository
                .findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new BusinessException(
                        "Transaction introuvable", "TRANSACTION_NOT_FOUND", HttpStatus.NOT_FOUND));

        return Map.of(
                "status",  payment.getStatus().name(),
                "plan",    payment.getSubscription().getPlan().name(),
                "endDate", payment.getSubscription().getEndDate() != null
                           ? payment.getSubscription().getEndDate().toString() : ""
        );
    }

    // ── HISTORY ───────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<PaymentTransactionDto> getHistory(Long userId) {
        return paymentTransactionRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(p -> PaymentTransactionDto.builder()
                        .id(p.getId()).gateway(p.getGateway()).amount(p.getAmount())
                        .operator(p.getOperator()).durationMonths(p.getDurationMonths())
                        .status(p.getStatus()).createdAt(p.getCreatedAt()).build())
                .toList();
    }

    // ── EXPIRE SUBSCRIPTIONS (scheduler) ──────────────────────────────────────
    @Transactional
    public void expireSubscriptions() {
        List<Subscription> expired = subscriptionRepository.findExpiredPremium(LocalDate.now());
        expired.forEach(sub -> {
            sub.setStatus(SubscriptionStatus.EXPIRED);
            sub.setPlan(SubscriptionPlan.FREE);
            subscriptionRepository.save(sub);
            log.info("Premium expiré pour userId={}", sub.getUser().getId());
        });
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    private Subscription createFreeSubscription(Long userId) {
        var user = userService.findUserById(userId);
        return subscriptionRepository.save(Subscription.builder()
                .user(user).plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.ACTIVE).build());
    }

    private int getPrice(int months) {
        return switch (months) {
            case 3  -> priceQuarterly;
            case 6  -> priceBiannual;
            case 12 -> priceYearly;
            default -> priceMonthly;
        };
    }
}
