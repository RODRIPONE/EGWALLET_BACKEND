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
public class CampayService {

    private final RestTemplate restTemplate;

    @Value("${app.payment.campay.base-url}")
    private String baseUrl;

    @Value("${app.payment.campay.token}")
    private String token;

    /**
     * Initie une demande de paiement Orange Money via Campay.
     * Retourne la réponse brute de Campay.
     */
    public CampayCollectResponse collect(String phone, BigDecimal amount,
                                          String description, Long externalReference) {
        String url = baseUrl + "/collect/";

        CampayCollectRequest body = new CampayCollectRequest();
        body.setAmount(amount.toPlainString());
        body.setCurrency("XAF");
        body.setFrom(sanitizePhone(phone));
        body.setDescription(description);
        body.setExternalReference(externalReference.toString());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Token " + token);

        HttpEntity<CampayCollectRequest> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<CampayCollectResponse> response = restTemplate.exchange(
                    url, HttpMethod.POST, request, CampayCollectResponse.class);

            log.info("Campay collect initié : phone={}, amount={}, ref={}",
                    sanitizePhone(phone), amount, externalReference);

            return response.getBody();
        } catch (RestClientException e) {
            log.error("Erreur appel Campay : {}", e.getMessage());
            throw new RuntimeException("Service Campay indisponible : " + e.getMessage());
        }
    }

    /**
     * Vérifie le statut d'une transaction Campay.
     */
    public CampayStatusResponse checkStatus(String reference) {
        String url = baseUrl + "/transaction/" + reference + "/";

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Token " + token);
        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<CampayStatusResponse> response = restTemplate.exchange(
                    url, HttpMethod.GET, request, CampayStatusResponse.class);
            return response.getBody();
        } catch (RestClientException e) {
            log.error("Erreur vérification Campay : {}", e.getMessage());
            throw new RuntimeException("Impossible de vérifier le statut Campay : " + e.getMessage());
        }
    }

    // ── Format du numéro : 237XXXXXXXXX (sans le +) ───────────────────────────
    private String sanitizePhone(String phone) {
        if (phone == null) return "";
        return phone.replace("+", "").replace(" ", "");
    }

    // ── DTOs internes ─────────────────────────────────────────────────────────

    @Data
    public static class CampayCollectRequest {
        private String amount;
        private String currency;
        private String from;
        private String description;
        @JsonProperty("external_reference")
        private String externalReference;
    }

    @Data
    public static class CampayCollectResponse {
        private String reference;
        private String status;
        @JsonProperty("ussd_code")
        private String ussdCode;
        private String operator;
        private String message;
    }

    @Data
    public static class CampayStatusResponse {
        private String reference;
        private String status;        // SUCCESSFUL | FAILED | PENDING
        private String amount;
        private String operator;
        @JsonProperty("external_reference")
        private String externalReference;
    }
}
