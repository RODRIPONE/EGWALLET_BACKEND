package com.egwallet.server.notification.service;

import com.egwallet.server.user.repository.DeviceTokenRepository;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FcmService {

    private final DeviceTokenRepository deviceTokenRepository;

    public void sendNotification(Long userId, String title, String body) {
        if (FirebaseApp.getApps().isEmpty()) {
            log.debug("Firebase non initialisé — notification ignorée pour userId={}", userId);
            return;
        }
        deviceTokenRepository.findByUserId(userId).forEach(dt -> {
            try {
                Message message = Message.builder()
                        .setToken(dt.getFcmToken())
                        .setNotification(com.google.firebase.messaging.Notification.builder()
                                .setTitle(title).setBody(body).build())
                        .build();
                FirebaseMessaging.getInstance().sendAsync(message);
                log.debug("FCM envoyé à userId={}, token={}...", userId,
                        dt.getFcmToken().substring(0, Math.min(10, dt.getFcmToken().length())));
            } catch (Exception e) {
                log.warn("Erreur FCM pour userId={}: {}", userId, e.getMessage());
            }
        });
    }
}
