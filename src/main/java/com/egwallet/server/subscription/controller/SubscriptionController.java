package com.egwallet.server.subscription.controller;

import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.subscription.dto.*;
import com.egwallet.server.subscription.service.SubscriptionService;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<SubscriptionDto>> getSubscription(
            @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(ApiResponse.success("Abonnement récupéré",
                subscriptionService.getSubscription(getUserId(ud))));
    }

    @PostMapping("/initiate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> initiatePayment(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody InitiatePaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Paiement initié",
                subscriptionService.initiatePayment(getUserId(ud), request)));
    }

    @GetMapping("/payment/{transactionId}/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPaymentStatus(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long transactionId) {
        return ResponseEntity.ok(ApiResponse.success("Statut récupéré",
                subscriptionService.getPaymentStatus(getUserId(ud), transactionId)));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<PaymentTransactionDto>>> getHistory(
            @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(ApiResponse.success("Historique récupéré",
                subscriptionService.getHistory(getUserId(ud))));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
