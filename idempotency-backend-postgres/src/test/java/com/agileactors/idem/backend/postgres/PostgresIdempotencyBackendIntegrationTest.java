package com.agileactors.idem.backend.postgres;

import com.agileactors.idem.spec.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for PostgreSQL idempotency backend using Testcontainers.
 */
@Testcontainers
class PostgresIdempotencyBackendIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("idempotency_test")
            .withUsername("test")
            .withPassword("test");

    private JdbcIdempotencyBackend backend;
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        // Create schema and table
        jdbcTemplate = new JdbcTemplate(createDataSource());
        createSchemaAndTable();
        
        // Create backend instance
        backend = new JdbcIdempotencyBackend(jdbcTemplate, "public", "idempotency_records");
    }

    private DataSource createDataSource() {
        com.zaxxer.hikari.HikariDataSource dataSource = new com.zaxxer.hikari.HikariDataSource();
        dataSource.setJdbcUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setDriverClassName(postgres.getDriverClassName());
        return dataSource;
    }

    private void createSchemaAndTable() {
        // Create table with the same structure as our migration
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS public.idempotency_records (
                id BIGSERIAL PRIMARY KEY,
                scope VARCHAR(255) NOT NULL,
                key VARCHAR(255) NOT NULL,
                request_hash VARCHAR(64) NULL,
                state VARCHAR(16) NOT NULL,
                status INTEGER NULL,
                headers_json TEXT NULL,
                body BYTEA NULL,
                body_truncated BOOLEAN NOT NULL DEFAULT FALSE,
                content_type VARCHAR(255) NULL,
                created_at TIMESTAMPTZ NOT NULL,
                expires_at TIMESTAMPTZ NOT NULL,
                version INTEGER NOT NULL DEFAULT 0
            )
            """);
        
        // Create indexes
        jdbcTemplate.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_idempotency_records_scope_key ON public.idempotency_records (scope, key)");
        jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_idempotency_records_expires_at ON public.idempotency_records (expires_at)");
        jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_idempotency_records_state ON public.idempotency_records (state)");
    }

    @Test
    void shouldAcquireNewRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-1";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        // When
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isTrue();
        assertThat(result.existing()).isNull();

        // Verify record was created in database
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().scope()).isEqualTo(scope);
        assertThat(record.get().key()).isEqualTo(key);
        assertThat(record.get().requestHash()).isEqualTo(requestHash);
        assertThat(record.get().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
        assertThat(record.get().version()).isEqualTo(0);
    }

    @Test
    void shouldNotAcquireExistingRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-2";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        // When - first acquisition
        AcquireResult firstResult = backend.tryAcquire(scope, key, ttl, requestHash);
        assertThat(firstResult.acquired()).isTrue();

        // When - second acquisition attempt
        AcquireResult secondResult = backend.tryAcquire(scope, key, ttl, "different-hash");

        // Then
        assertThat(secondResult.acquired()).isFalse();
        assertThat(secondResult.existing()).isNotNull();
        assertThat(secondResult.existing().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
    }

    @Test
    void shouldCompleteRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-3";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);

        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return Map.of("content-type", java.util.List.of("application/json"));
            }

            @Override
            public byte[] body() {
                return "{\"message\":\"success\"}".getBytes();
            }

            @Override
            public boolean bodyTruncated() {
                return false;
            }

            @Override
            public String contentType() {
                return "application/json";
            }
        };

        // When
        backend.complete(scope, key, snapshot);

        // Then
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(record.get().status()).isEqualTo(200);
        assertThat(record.get().contentType()).isEqualTo("application/json");
        assertThat(record.get().bodyTruncated()).isFalse();
        assertThat(record.get().version()).isEqualTo(1);
    }

    @Test
    void shouldReplayCompletedRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-4";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);

        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 201;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return Map.of("location", java.util.List.of("/api/resource/123"));
            }

            @Override
            public byte[] body() {
                return "{\"id\":123}".getBytes();
            }

            @Override
            public boolean bodyTruncated() {
                return false;
            }

            @Override
            public String contentType() {
                return "application/json";
            }
        };

        backend.complete(scope, key, snapshot);

        // When - try to acquire again with same hash
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(result.existing().status()).isEqualTo(201);
        assertThat(result.existing().bodyBytes()).isPresent();
        assertThat(new String(result.existing().bodyBytes().get())).contains("123");
    }

    @Test
    void shouldDetectPayloadMismatch() {
        // Given
        String scope = "test-scope";
        String key = "test-key-5";
        Duration ttl = Duration.ofMinutes(5);
        String originalHash = "hash123";

        backend.tryAcquire(scope, key, ttl, originalHash);

        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return Map.of();
            }

            @Override
            public byte[] body() {
                return "original".getBytes();
            }

            @Override
            public boolean bodyTruncated() {
                return false;
            }

            @Override
            public String contentType() {
                return "text/plain";
            }
        };

        backend.complete(scope, key, snapshot);

        // When - try to acquire with different hash
        AcquireResult result = backend.tryAcquire(scope, key, ttl, "different-hash");

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(result.existing().requestHash()).isEqualTo(originalHash);
    }

    @Test
    void shouldHandleInProgressRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-6";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // When - try to acquire again immediately
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
        assertThat(result.existing().requestHash()).isEqualTo(requestHash);
    }

    @Test
    void shouldExtendTtlOnHeartbeat() {
        // Given
        String scope = "test-scope";
        String key = "test-key-7";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // Get initial expiration time
        Optional<StoredRecord> initialRecord = backend.find(scope, key);
        assertThat(initialRecord).isPresent();
        Instant initialExpiresAt = initialRecord.get().expiresAt();

        // Wait a bit to ensure time difference
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // When
        Duration extension = Duration.ofMinutes(10);
        backend.heartbeat(scope, key, extension);

        // Then
        Optional<StoredRecord> updatedRecord = backend.find(scope, key);
        assertThat(updatedRecord).isPresent();
        assertThat(updatedRecord.get().expiresAt()).isAfter(initialExpiresAt);
    }

    @Test
    void shouldPurgeRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-8";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);
        assertThat(backend.find(scope, key)).isPresent();

        // When
        backend.purge(scope, key);

        // Then
        assertThat(backend.find(scope, key)).isEmpty();
    }

    @Test
    void shouldFailCompleteOnNonExistentRecord() {
        // Given
        String scope = "test-scope";
        String key = "non-existent-key";
        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return Map.of();
            }

            @Override
            public byte[] body() {
                return new byte[0];
            }

            @Override
            public boolean bodyTruncated() {
                return false;
            }

            @Override
            public String contentType() {
                return "text/plain";
            }
        };

        // When & Then
        assertThatThrownBy(() -> backend.complete(scope, key, snapshot))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No in-progress record found");
    }

    @Test
    void shouldHandleBodyTruncation() {
        // Given
        String scope = "test-scope";
        String key = "test-key-9";
        Duration ttl = Duration.ofMinutes(5);
        String requestHash = "hash123";

        backend.tryAcquire(scope, key, ttl, requestHash);

        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return Map.of();
            }

            @Override
            public byte[] body() {
                return "truncated content".getBytes();
            }

            @Override
            public boolean bodyTruncated() {
                return true;
            }

            @Override
            public String contentType() {
                return "text/plain";
            }
        };

        // When
        backend.complete(scope, key, snapshot);

        // Then
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().bodyTruncated()).isTrue();
        assertThat(record.get().bodyBytes()).isPresent();
        assertThat(new String(record.get().bodyBytes().get())).isEqualTo("truncated content");
    }
}
