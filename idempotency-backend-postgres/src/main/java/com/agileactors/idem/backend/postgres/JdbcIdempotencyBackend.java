package com.agileactors.idem.backend.postgres;

import com.agileactors.idem.spec.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * PostgreSQL implementation of IdempotencyBackend using JDBC.
 * Provides atomic operations for idempotency record management.
 */
public class JdbcIdempotencyBackend implements IdempotencyBackend {

    private static final Logger logger = LoggerFactory.getLogger(JdbcIdempotencyBackend.class);

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final String schema;
    private final String table;

    public JdbcIdempotencyBackend(JdbcTemplate jdbcTemplate, String schema, String table) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = new ObjectMapper();
        this.schema = schema;
        this.table = table;
    }

    @Override
    @Transactional
    public AcquireResult tryAcquire(String scope, String key, Duration ttl, String requestHash) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        
        // Try to insert a new record
        String insertSql = String.format(
            "INSERT INTO %s.%s (scope, key, request_hash, state, created_at, expires_at, version) " +
            "VALUES (?, ?, ?, ?, ?, ?, 0)",
            schema, table
        );
        
        try {
            int rowsAffected = jdbcTemplate.update(insertSql,
                scope, key, requestHash, StoredRecord.State.IN_PROGRESS.name(),
                Timestamp.from(now), Timestamp.from(expiresAt)
            );
            
            if (rowsAffected > 0) {
                // Successfully acquired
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
            }
        } catch (DuplicateKeyException e) {
            // Record already exists, continue to fetch it
            logger.debug("Record already exists for scope={}, key={}", scope, key);
        } catch (DataAccessException e) {
            logger.error("Database error during acquire for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to acquire idempotency record", e);
        }
        
        // Fetch existing record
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

    @Override
    @Transactional
    public void complete(String scope, String key, StoredSnapshot snapshot) {
        String updateSql = String.format(
            "UPDATE %s.%s SET state = ?, status = ?, headers_json = ?, body = ?, " +
            "body_truncated = ?, content_type = ?, version = version + 1 " +
            "WHERE scope = ? AND key = ? AND state = ?",
            schema, table
        );
        
        try {
            String headersJson = snapshot.headers() != null ? 
                objectMapper.writeValueAsString(snapshot.headers()) : null;
            
            int rowsAffected = jdbcTemplate.update(updateSql,
                StoredRecord.State.COMPLETED.name(),
                snapshot.status(),
                headersJson,
                snapshot.body(),
                snapshot.bodyTruncated(),
                snapshot.contentType(),
                scope, key, StoredRecord.State.IN_PROGRESS.name()
            );
            
            if (rowsAffected == 0) {
                throw new IllegalStateException(
                    String.format("No in-progress record found for scope=%s, key=%s", scope, key));
            }
            
            logger.debug("Completed idempotency record for scope={}, key={}", scope, key);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize headers", e);
        } catch (DataAccessException e) {
            logger.error("Database error during complete for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to complete idempotency record", e);
        }
    }

    @Override
    public Optional<StoredRecord> find(String scope, String key) {
        String selectSql = String.format(
            "SELECT * FROM %s.%s WHERE scope = ? AND key = ?",
            schema, table
        );
        
        try {
            return jdbcTemplate.query(selectSql, new IdempotencyRecordRowMapper(), scope, key)
                .stream()
                .findFirst();
        } catch (DataAccessException e) {
            logger.error("Database error during find for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to find idempotency record", e);
        }
    }

    @Override
    @Transactional
    public void purge(String scope, String key) {
        String deleteSql = String.format(
            "DELETE FROM %s.%s WHERE scope = ? AND key = ?",
            schema, table
        );
        
        try {
            int rowsAffected = jdbcTemplate.update(deleteSql, scope, key);
            logger.debug("Purged {} idempotency record(s) for scope={}, key={}", rowsAffected, scope, key);
        } catch (DataAccessException e) {
            logger.error("Database error during purge for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to purge idempotency record", e);
        }
    }

    @Override
    @Transactional
    public void heartbeat(String scope, String key, Duration extendBy) {
        String updateSql = String.format(
            "UPDATE %s.%s SET expires_at = GREATEST(expires_at, NOW()) + INTERVAL '%d seconds' " +
            "WHERE scope = ? AND key = ? AND state = ?",
            schema, table, extendBy.getSeconds()
        );
        
        try {
            int rowsAffected = jdbcTemplate.update(updateSql,
                scope, key, StoredRecord.State.IN_PROGRESS.name()
            );
            
            if (rowsAffected == 0) {
                logger.warn("No in-progress record found for heartbeat on scope={}, key={}", scope, key);
            } else {
                logger.debug("Extended TTL for scope={}, key={} by {} seconds", scope, key, extendBy.getSeconds());
            }
        } catch (DataAccessException e) {
            logger.error("Database error during heartbeat for scope={}, key={}", scope, key, e);
            throw new RuntimeException("Failed to extend idempotency record TTL", e);
        }
    }

    /**
     * Row mapper for converting database rows to StoredRecord objects.
     */
    private class IdempotencyRecordRowMapper implements RowMapper<StoredRecord> {
        @Override
        public StoredRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            // Extract all values from ResultSet immediately to avoid "ResultSet is closed" errors
            String scope = rs.getString("scope");
            String key = rs.getString("key");
            String requestHash = rs.getString("request_hash");
            String stateStr = rs.getString("state");
            Integer status = rs.getObject("status", Integer.class);
            String headersJson = rs.getString("headers_json");
            byte[] body = rs.getBytes("body");
            Boolean bodyTruncated = rs.getBoolean("body_truncated");
            String contentType = rs.getString("content_type");
            Instant createdAt = rs.getTimestamp("created_at").toInstant();
            Instant expiresAt = rs.getTimestamp("expires_at").toInstant();
            long version = rs.getLong("version");
            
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
                    return requestHash;
                }

                @Override
                public State state() {
                    return State.valueOf(stateStr);
                }

                @Override
                public Integer status() {
                    return status;
                }

                @Override
                public String headersJson() {
                    return headersJson;
                }

                @Override
                public Optional<byte[]> bodyBytes() {
                    return body != null ? Optional.of(body) : Optional.empty();
                }

                @Override
                public Boolean bodyTruncated() {
                    return bodyTruncated;
                }

                @Override
                public String contentType() {
                    return contentType;
                }

                @Override
                public Instant createdAt() {
                    return createdAt;
                }

                @Override
                public Instant expiresAt() {
                    return expiresAt;
                }

                @Override
                public long version() {
                    return version;
                }
            };
        }
    }
}
