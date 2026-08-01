package com.egwallet.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EgwalletServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(EgwalletServerApplication.class, args);
    }
}
