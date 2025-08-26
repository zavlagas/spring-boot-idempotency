package com.agileactors.idem.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for IdempotencyProperties validation logic.
 */
class IdempotencyPropertiesTest {

    private IdempotencyProperties properties;

    @BeforeEach
    void setUp() {
        properties = new IdempotencyProperties();
    }

    @Test
    void shouldValidateDefaultConfiguration() {
        // When: Using default configuration
        // Then: Should not throw any exception
        properties.validate();
        // No exception means validation passed
    }

    @Test
    void shouldThrowExceptionWhenTtlSecondsLessThanOne() {
        // Given: Invalid TTL seconds
        properties.setTtlSeconds(0);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.ttlSeconds must be >= 1, but was 0");
    }

    @Test
    void shouldThrowExceptionWhenTtlSecondsNegative() {
        // Given: Negative TTL seconds
        properties.setTtlSeconds(-1);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.ttlSeconds must be >= 1, but was -1");
    }

    @Test
    void shouldAcceptValidTtlSeconds() {
        // Given: Valid TTL seconds
        properties.setTtlSeconds(1);
        properties.setTtlSeconds(3600);
        properties.setTtlSeconds(86400);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldThrowExceptionWhenMaxBodyBytesNegative() {
        // Given: Negative max body bytes
        properties.setMaxBodyBytes(-1);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.maxBodyBytes must be >= 0, but was -1");
    }

    @Test
    void shouldAcceptValidMaxBodyBytes() {
        // Given: Valid max body bytes
        properties.setMaxBodyBytes(0);
        properties.setMaxBodyBytes(1024);
        properties.setMaxBodyBytes(1048576);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldThrowExceptionWhenLeaseHeartbeatSecondsLessThanOne() {
        // Given: Invalid lease heartbeat seconds
        properties.setLeaseHeartbeatSeconds(0);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.leaseHeartbeatSeconds must be >= 1, but was 0");
    }

    @Test
    void shouldThrowExceptionWhenLeaseHeartbeatSecondsNegative() {
        // Given: Negative lease heartbeat seconds
        properties.setLeaseHeartbeatSeconds(-1);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.leaseHeartbeatSeconds must be >= 1, but was -1");
    }

    @Test
    void shouldAcceptValidLeaseHeartbeatSeconds() {
        // Given: Valid lease heartbeat seconds
        properties.setLeaseHeartbeatSeconds(1);
        properties.setLeaseHeartbeatSeconds(15);
        properties.setLeaseHeartbeatSeconds(60);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldThrowExceptionWhenInProgressHttpStatusBelow400() {
        // Given: HTTP status below 400
        properties.setInProgressHttpStatus(399);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.inProgressHttpStatus must be in range [400..599], but was 399");
    }

    @Test
    void shouldThrowExceptionWhenInProgressHttpStatusAbove599() {
        // Given: HTTP status above 599
        properties.setInProgressHttpStatus(600);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.inProgressHttpStatus must be in range [400..599], but was 600");
    }

    @Test
    void shouldAcceptValidInProgressHttpStatus() {
        // Given: Valid HTTP status codes
        properties.setInProgressHttpStatus(400);
        properties.setInProgressHttpStatus(425);
        properties.setInProgressHttpStatus(500);
        properties.setInProgressHttpStatus(599);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldThrowExceptionWhenCleanupEnabledButCronEmpty() {
        // Given: Cleanup enabled but cron expression is empty
        properties.setCleanupEnabled(true);
        properties.setCleanupCron("");

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.cleanupCron must not be null or empty when cleanup is enabled");
    }

    @Test
    void shouldThrowExceptionWhenCleanupEnabledButCronNull() {
        // Given: Cleanup enabled but cron expression is null
        properties.setCleanupEnabled(true);
        properties.setCleanupCron(null);

        // When & Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.cleanupCron must not be null or empty when cleanup is enabled");
    }

    @Test
    void shouldAcceptValidCleanupCron() {
        // Given: Valid cleanup cron expressions
        properties.setCleanupEnabled(true);
        properties.setCleanupCron("0 0 * * * *");
        properties.validate();

        properties.setCleanupCron("0 0 2 * * *");
        properties.validate();
    }

    @Test
    void shouldAcceptEmptyCronWhenCleanupDisabled() {
        // Given: Cleanup disabled with empty cron
        properties.setCleanupEnabled(false);
        properties.setCleanupCron("");

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldAcceptNullCronWhenCleanupDisabled() {
        // Given: Cleanup disabled with null cron
        properties.setCleanupEnabled(false);
        properties.setCleanupCron(null);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldValidatePostgresBackendWithDatasourceUrl() {
        // Given: PostgreSQL backend with datasource URL
        properties.setBackend(Backend.POSTGRES);
        properties.setDatasourceUrl("jdbc:postgresql://localhost:5432/test");

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldValidatePostgresBackendWithHostDataSource() {
        // Given: PostgreSQL backend without datasource URL but with host DataSource available
        properties.setBackend(Backend.POSTGRES);
        properties.setDatasourceUrl(null);

        // When & Then: Should not throw exception (host DataSource is available in test environment)
        properties.validate();
    }

    @Test
    void shouldValidateRedisBackendWithExplicitHost() {
        // Given: Redis backend with explicit host
        properties.setBackend(Backend.REDIS);
        properties.setRedisHost("redis.example.com");

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldThrowExceptionWhenRedisBackendWithoutHostOrConnectionFactory() {
        // Given: Redis backend with default host and no RedisConnectionFactory available
        properties.setBackend(Backend.REDIS);
        properties.setRedisHost("localhost");

        // When & Then: Should throw exception since RedisConnectionFactory is not available in core module
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Redis backend requires either idempotency.redis.host to be explicitly set to a non-localhost value " +
                "or a host RedisConnectionFactory to be available. Neither condition is met.");
    }

    @Test
    void shouldValidateAutoBackend() {
        // Given: Auto backend
        properties.setBackend(Backend.AUTO);

        // When & Then: Should not throw exception
        properties.validate();
    }

    @Test
    void shouldValidateMultipleInvalidProperties() {
        // Given: Multiple invalid properties
        properties.setTtlSeconds(-1);
        properties.setMaxBodyBytes(-100);
        properties.setLeaseHeartbeatSeconds(0);
        properties.setInProgressHttpStatus(300);

        // When & Then: Should throw exception with first validation error
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.ttlSeconds must be >= 1, but was -1");
    }

    @Test
    void shouldValidatePropertiesAfterModification() {
        // Given: Valid initial configuration
        properties.validate();

        // When: Modifying properties to invalid values
        properties.setTtlSeconds(0);

        // Then: Should throw exception
        assertThatThrownBy(() -> properties.validate())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("idempotency.ttlSeconds must be >= 1, but was 0");

        // When: Fixing the property
        properties.setTtlSeconds(1);

        // Then: Should validate successfully
        properties.validate();
    }
}
