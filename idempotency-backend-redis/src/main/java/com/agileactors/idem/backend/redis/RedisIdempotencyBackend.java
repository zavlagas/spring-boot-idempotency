package com.agileactors.idem.backend.redis;

import com.agileactors.idem.spec.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Redis implementation of IdempotencyBackend using Lua scripts for atomicity.
 * Uses Redis hashes to store idempotency records with TTL.
 */
public class RedisIdempotencyBackend implements IdempotencyBackend {

    private static final Logger logger = LoggerFactory.getLogger(RedisIdempotencyBackend.class);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final String keyPrefix;
    private final int retentionSeconds;

    // Lua scripts for atomic operations
    private final RedisScript<Long> acquireScript;
    private final RedisScript<Long> completeScript;
    private final RedisScript<Long> heartbeatScript;

    public RedisIdempotencyBackend(RedisTemplate<String, String> redisTemplate, 
                                   String keyPrefix, 
                                   int retentionSeconds) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.keyPrefix = keyPrefix;
        this.retentionSeconds = retentionSeconds;

        // Load Lua scripts
        this.acquireScript = new DefaultRedisScript<>(
            loadScript("scripts/acquire.lua"), Long.class);
        this.completeScript = new DefaultRedisScript<>(
            loadScript("scripts/complete.lua"), Long.class);
        this.heartbeatScript = new DefaultRedisScript<>(
            loadScript("scripts/heartbeat.lua"), Long.class);
    }

    @Override
    public AcquireResult tryAcquire(String scope, String key, Duration ttl, String requestHash) {
        String redisKey = buildKey(scope, key);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);

        try {
            List<String> keys = Collections.singletonList(redisKey);
            List<String> args = Arrays.asList(
                StoredRecord.State.IN_PROGRESS.name(),
                requestHash != null ? requestHash : "",
                String.valueOf(now.toEpochMilli()),
                String.valueOf(expiresAt.toEpochMilli()),
                String.valueOf(ttl.getSeconds())
            );

            Long result = redisTemplate.execute(acquireScript, keys, args.toArray());
            
            if (result != null && result == 1L) {
                // Successfully acquired
                logger.debug("Acquired idempotency record for scope={}, key={}", scope, key);
                return new AcquireResult() {
                    @Override
                    public boolean acquired() {
                        return true;
                    }

                    @Override
                    public StoredRecord existing() {
                        return null;
                    }
                };
            } else {
                // Record already exists, fetch it
                logger.debug("Record already exists for scope={}, key={}", scope, key);
                Optional<StoredRecord> existingRecord = find(scope, key);
                return new AcquireResult() {
                    @Override
                    public boolean acquired() {
                        return false;
                    }

                    @Override
                    public StoredRecord existing() {
                        return existingRecord.orElse(null);
                    }
                };
            }
        } catch (Exception e) {
            logger.error("Redis error during acquire for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to acquire idempotency record", e);
        }
    }

    @Override
    public void complete(String scope, String key, StoredSnapshot snapshot) {
        String redisKey = buildKey(scope, key);

        try {
            String headersJson = snapshot.headers() != null ? 
                objectMapper.writeValueAsString(snapshot.headers()) : null;

            List<String> keys = Collections.singletonList(redisKey);
            List<String> args = Arrays.asList(
                StoredRecord.State.COMPLETED.name(),
                String.valueOf(snapshot.status()),
                headersJson != null ? headersJson : "",
                snapshot.body() != null ? Base64.getEncoder().encodeToString(snapshot.body()) : "",
                String.valueOf(snapshot.bodyTruncated()),
                snapshot.contentType() != null ? snapshot.contentType() : "",
                String.valueOf(retentionSeconds)
            );

            Long result = redisTemplate.execute(completeScript, keys, args.toArray());
            
            if (result != null && result == 1L) {
                logger.debug("Completed idempotency record for scope={}, key={}", scope, key);
            } else {
                throw new IllegalStateException(
                    String.format("No in-progress record found for scope=%s, key=%s", scope, key));
            }
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize headers", e);
        } catch (IllegalStateException e) {
            // Re-throw IllegalStateException as-is (e.g., "No in-progress record found")
            throw e;
        } catch (Exception e) {
            logger.error("Redis error during complete for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to complete idempotency record", e);
        }
    }

    @Override
    public Optional<StoredRecord> find(String scope, String key) {
        String redisKey = buildKey(scope, key);

        try {
            Map<Object, Object> hash = redisTemplate.opsForHash().entries(redisKey);
            
            if (hash.isEmpty()) {
                return Optional.empty();
            }

            StoredRecord record = createStoredRecordFromHash(scope, key, hash);
            return Optional.of(record);
        } catch (Exception e) {
            logger.error("Redis error during find for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to find idempotency record", e);
        }
    }

    @Override
    public void purge(String scope, String key) {
        String redisKey = buildKey(scope, key);

        try {
            Boolean deleted = redisTemplate.delete(redisKey);
            if (Boolean.TRUE.equals(deleted)) {
                logger.debug("Purged idempotency record for scope={}, key={}", scope, key);
            } else {
                logger.debug("No idempotency record found to purge for scope={}, key={}", scope, key);
            }
        } catch (Exception e) {
            logger.error("Redis error during purge for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to purge idempotency record", e);
        }
    }

    @Override
    public void heartbeat(String scope, String key, Duration extendBy) {
        String redisKey = buildKey(scope, key);

        try {
            List<String> keys = Collections.singletonList(redisKey);
            List<String> args = Collections.singletonList(String.valueOf(extendBy.getSeconds()));

            Long result = redisTemplate.execute(heartbeatScript, keys, args.toArray());
            
            if (result != null && result == 1L) {
                logger.debug("Extended TTL for scope={}, key={} by {} seconds", scope, key, extendBy.getSeconds());
            } else {
                logger.warn("No in-progress record found for heartbeat on scope={}, key={}", scope, key);
            }
        } catch (Exception e) {
            logger.error("Redis error during heartbeat for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to extend idempotency record TTL", e);
        }
    }

    /**
     * Builds the Redis key for a given scope and key.
     */
    private String buildKey(String scope, String key) {
        return String.format("%s:%s:%s", keyPrefix, scope, key);
    }

    /**
     * Loads a Lua script from the classpath.
     */
    private String loadScript(String scriptPath) {
        try {
            return new String(getClass().getClassLoader()
                .getResourceAsStream(scriptPath)
                .readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Failed to load Lua script: " + scriptPath, e);
        }
    }

    /**
     * Creates a StoredRecord from Redis hash data.
     */
    private StoredRecord createStoredRecordFromHash(String scope, String key, Map<Object, Object> hash) {
        return new StoredRecord() {
            @Override
            public String scope() {
                return scope;
            }

            @Override
            public String key() {
                return key;
            }

            @Override
            public String requestHash() {
                Object value = hash.get("requestHash");
                return value != null ? value.toString() : null;
            }

            @Override
            public State state() {
                Object value = hash.get("state");
                return value != null ? State.valueOf(value.toString()) : null;
            }

            @Override
            public Integer status() {
                Object value = hash.get("status");
                return value != null ? Integer.valueOf(value.toString()) : null;
            }

            @Override
            public String headersJson() {
                Object value = hash.get("headersJson");
                return value != null ? value.toString() : null;
            }

            @Override
            public Optional<byte[]> bodyBytes() {
                Object value = hash.get("body");
                if (value != null && !value.toString().isEmpty()) {
                    try {
                        return Optional.of(Base64.getDecoder().decode(value.toString()));
                    } catch (IllegalArgumentException e) {
                        logger.warn("Failed to decode body for scope={}, key={}", scope, key, e);
                        return Optional.empty();
                    }
                }
                return Optional.empty();
            }

            @Override
            public Boolean bodyTruncated() {
                Object value = hash.get("bodyTruncated");
                return value != null ? Boolean.valueOf(value.toString()) : false;
            }

            @Override
            public String contentType() {
                Object value = hash.get("contentType");
                return value != null ? value.toString() : null;
            }

            @Override
            public Instant createdAt() {
                Object value = hash.get("createdAt");
                if (value != null) {
                    try {
                        return Instant.ofEpochMilli(Long.parseLong(value.toString()));
                    } catch (NumberFormatException e) {
                        logger.warn("Failed to parse createdAt for scope={}, key={}", scope, key, e);
                        return Instant.now();
                    }
                }
                return Instant.now();
            }

            @Override
            public Instant expiresAt() {
                Object value = hash.get("expiresAt");
                if (value != null) {
                    try {
                        return Instant.ofEpochMilli(Long.parseLong(value.toString()));
                    } catch (NumberFormatException e) {
                        logger.warn("Failed to parse expiresAt for scope={}, key={}", scope, key, e);
                        return Instant.now().plus(Duration.ofHours(1));
                    }
                }
                return Instant.now().plus(Duration.ofHours(1));
            }

            @Override
            public long version() {
                Object value = hash.get("version");
                if (value != null) {
                    try {
                        return Long.parseLong(value.toString());
                    } catch (NumberFormatException e) {
                        logger.warn("Failed to parse version for scope={}, key={}", scope, key, e);
                        return 0L;
                    }
                }
                return 0L;
            }
        };
    }
}
