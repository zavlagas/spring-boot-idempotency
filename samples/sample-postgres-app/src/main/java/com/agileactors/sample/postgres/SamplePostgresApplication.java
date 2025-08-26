package com.agileactors.sample.postgres;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Sample application demonstrating PostgreSQL backend for idempotency.
 */
@SpringBootApplication
public class SamplePostgresApplication {

    public static void main(String[] args) {
        SpringApplication.run(SamplePostgresApplication.class, args);
    }
}
