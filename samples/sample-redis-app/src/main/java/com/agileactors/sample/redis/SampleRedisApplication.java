package com.agileactors.sample.redis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Sample application demonstrating Redis backend for idempotency.
 */
@SpringBootApplication
public class SampleRedisApplication {

    public static void main(String[] args) {
        SpringApplication.run(SampleRedisApplication.class, args);
    }
}
