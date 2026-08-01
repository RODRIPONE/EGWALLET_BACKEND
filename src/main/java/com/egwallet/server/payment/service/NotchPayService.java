package com.egwallet.server.payment.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotchPayService {

    private final RestTemplate restTemplate;

    @Value("${app.payment.notchpay.base-url}")
    private String baseUrl;

    @Value("${app.payment.notchpay.public-key}")
    private String publicKey;

    @Value("${app.payment.notchpay.secret-key}")
    private String secretKey;

    /**
     * Initie un paiement Mobile Money via NotchPay.
     * Supporte Orange Money et MTN MoMo Cameroun.
     */
    public NotchPayInitResponse initiatePayment(String phone, BigDecimal amount,
                                                 String description, String channel,
                                                 Long externalReference) {
        String url = baseUrl + "/payments";

        NotchPayInitRequest body = new NotchPayInitRequest();
        body.setAmount(amount.intValue());
        body.setCurrency("XAF");
        body.setPhone(sanitizePhone(phone));
        body.setDescription(description);
        body.setChannel(channel);        // "cm.orange" ou "cm.mtn"
        body.setReference(externalReference.toString());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", publicKey);
        headers.set("X-Grant", secretKey);

        HttpEntity<NotchPayInitRequest> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<NotchPayInitResponse> response = restTemplate.exchange(
                    url, HttpMethod.POST, request, NotchPayInitResponse.class);

            log.info("NotchPay paiement initié : phone={}, amount={}, ref={}",
                    sanitizePhone(phone), amount, externalReference);

            return response.getBody();
        } catch (RestClientException e) {
            log.error("Erreur appel NotchPay : {}", e.getMessage());
            throw new RuntimeException("Service NotchPay indisponible : " + e.getMessage());
        }
    }

    /**
     * Vérifie le statut d'un paiement NotchPay.
     */
    public NotchPayStatusResponse checkStatus(String reference) {
        String url = baseUrl + "/payments/" + reference;

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", publicKey);
        headers.set("X-Grant", secretKey);
        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<NotchPayStatusResponse> response = restTemplate.exchange(
                    url, HttpMethod.GET, request, NotchPayStatusResponse.class);
            return response.getBody();
        } catch (RestClientException e) {
            log.error("Erreur vérification NotchPay : {}", e.getMessage());
            throw new RuntimeException("Impossible de vérifier le statut NotchPay");
        }
    }

    /**
     * Convertit l'opérateur en channel NotchPay.
     * ORANGE → cm.orange | MTN → cm.mtn
     */
    public static String toChannel(String operator) {
        return switch (operator.toUpperCase()) {
            case "ORANGE" -> "cm.orange";
            case "MTN"    -> "cm.mtn";
            default       -> "cm.orange";
        };
    }

    private String sanitizePhone(String phone) {
        if (phone == null) return "";
        return phone.replace("+", "").replace(" ", "");
    }

    // ── DTOs internes ─────────────────────────────────────────────────────────

    @Data
    public static class NotchPayInitRequest {
        private int amount;
        private String currency;
        private String phone;
        private String description;
        private String channel;
        private String reference;
    }

    @Data
    public static class NotchPayInitResponse {
        private String status;        // "created" | "failed"
        private String message;
        private String reference;
        private String trxref;

        @JsonProperty("authorization_url")
        private String authorizationUrl;
    }

    @Data
    public static class NotchPayStatusResponse {
        private String status;        // "complete" | "pending" | "failed" | "incomplete"
        private String reference;
        private String trxref;
        private String message;
        private int amount;
        private String currency;
    }
}
