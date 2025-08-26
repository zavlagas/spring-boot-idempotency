package com.agileactors.idem.sample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Sample Spring Boot application to test the idempotency starter.
 * This application will start but fail when the aspect tries to use the backend.
 */
@SpringBootApplication
public class SamplePostgresApplication {

    public static void main(String[] args) {
        SpringApplication.run(SamplePostgresApplication.class, args);
    }
}
