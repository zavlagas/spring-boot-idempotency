package com.agileactors.idem.backend.redis;

import com.agileactors.idem.spec.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for RedisIdempotencyBackend using Testcontainers.
 */
@Testcontainers
class RedisIdempotencyBackendIntegrationTest {

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
        .withExposedPorts(6379);

    private RedisIdempotencyBackend backend;
    private RedisTemplate<String, String> redisTemplate;
    private LettuceConnectionFactory connectionFactory;

    @BeforeEach
    void setUp() {
        // Create Redis connection factory
        connectionFactory = new LettuceConnectionFactory(
            redis.getHost(), redis.getMappedPort(6379));
        
        // Start the connection factory
        connectionFactory.start();

        // Create Redis template
        redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(connectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new StringRedisSerializer());
        redisTemplate.setHashKeySerializer(new StringRedisSerializer());
        redisTemplate.setHashValueSerializer(new StringRedisSerializer());
        redisTemplate.afterPropertiesSet();

        // Create backend
        backend = new RedisIdempotencyBackend(redisTemplate, "idem", 3600);
    }

    @AfterEach
    void tearDown() {
        if (connectionFactory != null) {
            connectionFactory.stop();
        }
    }

    @Test
    void shouldAcquireNewRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-1";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash123";

        // When
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isTrue();
        assertThat(result.existing()).isNull();

        // Verify record was created in Redis
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().scope()).isEqualTo(scope);
        assertThat(record.get().key()).isEqualTo(key);
        assertThat(record.get().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
        assertThat(record.get().requestHash()).isEqualTo(requestHash);
        assertThat(record.get().version()).isEqualTo(0L);
    }

    @Test
    void shouldNotAcquireExistingRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-2";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash456";

        // First acquisition
        backend.tryAcquire(scope, key, ttl, requestHash);

        // When - try to acquire again
        AcquireResult result = backend.tryAcquire(scope, key, ttl, "different-hash");

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
        assertThat(result.existing().requestHash()).isEqualTo(requestHash);
    }

    @Test
    void shouldCompleteRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-3";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash789";

        backend.tryAcquire(scope, key, ttl, requestHash);

        StoredSnapshot snapshot = createTestSnapshot();

        // When
        backend.complete(scope, key, snapshot);

        // Then
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(record.get().status()).isEqualTo(snapshot.status());
        assertThat(record.get().bodyTruncated()).isEqualTo(snapshot.bodyTruncated());
        assertThat(record.get().contentType()).isEqualTo(snapshot.contentType());
        assertThat(record.get().version()).isEqualTo(1L);
    }

    @Test
    void shouldReplayCompletedRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-4";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash101";

        backend.tryAcquire(scope, key, ttl, requestHash);
        StoredSnapshot snapshot = createTestSnapshot();
        backend.complete(scope, key, snapshot);

        // When - try to acquire again
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(result.existing().status()).isEqualTo(snapshot.status());
    }

    @Test
    void shouldDetectPayloadMismatch() {
        // Given
        String scope = "test-scope";
        String key = "test-key-5";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash1 = "hash111";
        String requestHash2 = "hash222";

        backend.tryAcquire(scope, key, ttl, requestHash1);
        StoredSnapshot snapshot = createTestSnapshot();
        backend.complete(scope, key, snapshot);

        // When - try to acquire with different hash
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash2);

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.COMPLETED);
        assertThat(result.existing().requestHash()).isEqualTo(requestHash1);
    }

    @Test
    void shouldHandleInProgressRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-6";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash333";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // When - try to acquire again with same hash
        AcquireResult result = backend.tryAcquire(scope, key, ttl, requestHash);

        // Then
        assertThat(result.acquired()).isFalse();
        assertThat(result.existing()).isNotNull();
        assertThat(result.existing().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
    }

    @Test
    void shouldExtendTtlOnHeartbeat() {
        // Given
        String scope = "test-scope";
        String key = "test-key-7";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash444";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // When
        backend.heartbeat(scope, key, Duration.ofSeconds(30));

        // Then
        Optional<StoredRecord> record = backend.find(scope, key);
        assertThat(record).isPresent();
        assertThat(record.get().state()).isEqualTo(StoredRecord.State.IN_PROGRESS);
    }

    @Test
    void shouldPurgeRecord() {
        // Given
        String scope = "test-scope";
        String key = "test-key-8";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash555";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // Verify record exists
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
        String key = "test-key-9";
        StoredSnapshot snapshot = createTestSnapshot();

        // When & Then
        assertThatThrownBy(() -> backend.complete(scope, key, snapshot))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("No in-progress record found");
    }

    @Test
    void shouldHandleBodyTruncation() {
        // Given
        String scope = "test-scope";
        String key = "test-key-10";
        Duration ttl = Duration.ofSeconds(60);
        String requestHash = "hash666";

        backend.tryAcquire(scope, key, ttl, requestHash);

        // Create snapshot with truncated body
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        
        StoredSnapshot snapshot = new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, List<String>> headers() {
                Map<String, List<String>> result = new HashMap<>();
                headers.forEach((k, v) -> result.put(k, List.of(v)));
                return result;
            }

            @Override
            public byte[] body() {
                return "{\"message\":\"Hello World\"}".getBytes();
            }

            @Override
            public boolean bodyTruncated() {
                return true;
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
        assertThat(record.get().bodyTruncated()).isTrue();
        assertThat(record.get().bodyBytes()).isPresent();
        assertThat(new String(record.get().bodyBytes().get())).isEqualTo("{\"message\":\"Hello World\"}");
    }

    private StoredSnapshot createTestSnapshot() {
        return new StoredSnapshot() {
            @Override
            public int status() {
                return 200;
            }

            @Override
            public Map<String, List<String>> headers() {
                Map<String, List<String>> headers = new HashMap<>();
                headers.put("Content-Type", List.of("application/json"));
                headers.put("X-Request-ID", List.of("req-123"));
                return headers;
            }

            @Override
            public byte[] body() {
                return "{\"message\":\"Hello World\"}".getBytes();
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
    }
}
