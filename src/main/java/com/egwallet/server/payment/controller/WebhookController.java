package com.egwallet.server.payment.controller;

import com.egwallet.server.payment.dto.CampayWebhookPayload;
import com.egwallet.server.payment.dto.NotchPayWebhookPayload;
import com.egwallet.server.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final SubscriptionService subscriptionService;

    @Value("${app.payment.campay.webhook-secret:}")
    private String campaySecret;

    @PostMapping("/campay")
    public ResponseEntity<Map<String, Boolean>> campayWebhook(
            @RequestBody CampayWebhookPayload payload,
            @RequestHeader(value = "X-Campay-Signature", required = false) String signature) {

        log.info("Webhook Campay reçu : status={}, ref={}", payload.getStatus(), payload.getExternalReference());

        try {
            if ("SUCCESSFUL".equals(payload.getStatus())) {
                Long paymentId = Long.parseLong(payload.getExternalReference());
                subscriptionService.confirmPayment(paymentId, payload.getReference());
            } else if ("FAILED".equals(payload.getStatus())) {
                Long paymentId = Long.parseLong(payload.getExternalReference());
                subscriptionService.failPayment(paymentId, "Paiement refusé par l'opérateur");
            }
        } catch (Exception e) {
            log.error("Erreur traitement webhook Campay : {}", e.getMessage());
        }

        return ResponseEntity.ok(Map.of("received", true));
    }

    @PostMapping("/notchpay")
    public ResponseEntity<Map<String, Boolean>> notchPayWebhook(
            @RequestBody NotchPayWebhookPayload payload,
            @RequestHeader(value = "X-Notchpay-Signature", required = false) String signature) {

        log.info("Webhook NotchPay reçu : status={}", payload.getStatus());

        try {
            if ("complete".equals(payload.getStatus())) {
                Long paymentId = Long.parseLong(payload.getReference());
                subscriptionService.confirmPayment(paymentId, payload.getTrxref());
            } else if ("failed".equals(payload.getStatus())) {
                Long paymentId = Long.parseLong(payload.getReference());
                subscriptionService.failPayment(paymentId, payload.getMessage());
            }
        } catch (Exception e) {
            log.error("Erreur traitement webhook NotchPay : {}", e.getMessage());
        }

        return ResponseEntity.ok(Map.of("received", true));
    }
}
