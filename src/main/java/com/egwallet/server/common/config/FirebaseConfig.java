package com.egwallet.server.common.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Configuration
public class FirebaseConfig {

    @Value("${app.firebase.credentials-path}")
    private String credentialsPath;

    @Value("${app.firebase.enabled}")
    private boolean firebaseEnabled;

    @PostConstruct
    public void initialize() {
        if (!firebaseEnabled) {
            log.info("Firebase désactivé (app.firebase.enabled=false)");
            return;
        }

        if (!FirebaseApp.getApps().isEmpty()) {
            log.info("Firebase déjà initialisé");
            return;
        }

        try {
            InputStream serviceAccount = loadCredentials();
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();
            FirebaseApp.initializeApp(options);
            log.info("Firebase Admin SDK initialisé avec succès");
        } catch (IOException e) {
            log.warn("Firebase non initialisé : fichier de credentials introuvable ({}). " +
                    "Les notifications push seront désactivées.", credentialsPath);
        }
    }

    private InputStream loadCredentials() throws IOException {
        // Cherche d'abord dans le classpath, puis sur le filesystem
        InputStream stream = getClass().getClassLoader()
                .getResourceAsStream(credentialsPath);
        if (stream != null) return stream;
        return new FileInputStream(credentialsPath);
    }
}
