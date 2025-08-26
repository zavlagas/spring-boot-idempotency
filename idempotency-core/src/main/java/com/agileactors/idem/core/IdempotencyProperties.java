package com.agileactors.idem.core;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@ConfigurationProperties("idempotency")
@Validated
public class IdempotencyProperties {

    @NotNull
    private String header = "Idempotency-Key";

    @Min(1)
    private int ttlSeconds = 86400;

    private boolean includeRequestHash = true;

    @Min(100)
    private int inProgressHttpStatus = 425;

    @Min(1)
    private int maxBodyBytes = 1048576;

    @NotNull
    private Backend backend = Backend.AUTO;

    private boolean cleanupEnabled = true;

    @NotNull
    private String cleanupCron = "0 0 * * * *";

    private boolean storeBody = true;

    private boolean storeHeaders = true;

    private boolean compressBody = true;

    @Min(1)
    private int leaseHeartbeatSeconds = 15;

    private Integer inProgressRetryAfterSeconds = null;

    @Min(0)
    private int inProgressRetryJitterSeconds = 5;

    // Data source configuration
    private String datasourceUrl;
    private String datasourceUsername;
    private String datasourcePassword;
    private String datasourceDriverClassName;

    // Redis configuration
    private String redisHost = "localhost";
    private int redisPort = 6379;
    private String redisPassword;
    private int redisDatabase = 0;
    private int redisTimeout = 2000;

    // Header redaction
    private String redactHeaders = "Authorization,Cookie,Set-Cookie";

    /**
     * Validates configuration properties after construction.
     * 
     * @throws IllegalStateException if configuration is invalid
     */
    @PostConstruct
    public void validate() {
        // Validate numeric ranges
        if (ttlSeconds < 1) {
            throw new IllegalStateException("idempotency.ttlSeconds must be >= 1, but was " + ttlSeconds);
        }
        
        if (maxBodyBytes < 0) {
            throw new IllegalStateException("idempotency.maxBodyBytes must be >= 0, but was " + maxBodyBytes);
        }
        
        if (leaseHeartbeatSeconds < 1) {
            throw new IllegalStateException("idempotency.leaseHeartbeatSeconds must be >= 1, but was " + leaseHeartbeatSeconds);
        }
        
        // Validate HTTP status code range
        if (inProgressHttpStatus < 400 || inProgressHttpStatus > 599) {
            throw new IllegalStateException("idempotency.inProgressHttpStatus must be in range [400..599], but was " + inProgressHttpStatus);
        }
        
        // Validate cleanup cron expression
        if (cleanupEnabled && (cleanupCron == null || cleanupCron.trim().isEmpty())) {
            throw new IllegalStateException("idempotency.cleanupCron must not be null or empty when cleanup is enabled");
        }
        
        // Validate backend-specific configuration
        validateBackendConfiguration();
    }
    
    /**
     * Validates backend-specific configuration requirements.
     */
    private void validateBackendConfiguration() {
        switch (backend) {
            case POSTGRES:
                validatePostgresConfiguration();
                break;
            case REDIS:
                validateRedisConfiguration();
                break;
            case AUTO:
                // Auto mode doesn't require specific validation
                break;
        }
    }
    
    /**
     * Validates PostgreSQL backend configuration.
     */
    private void validatePostgresConfiguration() {
        // If datasource.url is not provided, we need to ensure a host DataSource is available
        if (datasourceUrl == null || datasourceUrl.trim().isEmpty()) {
            // Check if we can find a DataSource class to indicate host DataSource availability
            try {
                Class.forName("javax.sql.DataSource");
                // Host DataSource is available, configuration is valid
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(
                    "PostgreSQL backend requires either idempotency.datasource.url to be set " +
                    "or a host DataSource to be available. Neither condition is met."
                );
            }
        }
    }
    
    /**
     * Validates Redis backend configuration.
     */
    private void validateRedisConfiguration() {
        // If redis.host is explicitly set to a non-localhost value, that's sufficient
        if (redisHost != null && !redisHost.trim().isEmpty() && !"localhost".equals(redisHost.trim())) {
            // Explicit host is set, configuration is valid
            return;
        }
        
        // If we're using localhost or no host, we need to ensure a RedisConnectionFactory is available
        try {
            Class.forName("org.springframework.data.redis.connection.RedisConnectionFactory");
            // Host Redis is available, configuration is valid
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                "Redis backend requires either idempotency.redis.host to be explicitly set to a non-localhost value " +
                "or a host RedisConnectionFactory to be available. Neither condition is met."
            );
        }
    }

    // Getters and Setters
    public String getHeader() { return header; }
    public void setHeader(String header) { this.header = header; }

    public int getTtlSeconds() { return ttlSeconds; }
    public void setTtlSeconds(int ttlSeconds) { this.ttlSeconds = ttlSeconds; }

    public boolean isIncludeRequestHash() { return includeRequestHash; }
    public void setIncludeRequestHash(boolean includeRequestHash) { this.includeRequestHash = includeRequestHash; }

    public int getInProgressHttpStatus() { return inProgressHttpStatus; }
    public void setInProgressHttpStatus(int inProgressHttpStatus) { this.inProgressHttpStatus = inProgressHttpStatus; }

    public int getMaxBodyBytes() { return maxBodyBytes; }
    public void setMaxBodyBytes(int maxBodyBytes) { this.maxBodyBytes = maxBodyBytes; }

    public Backend getBackend() { return backend; }
    public void setBackend(Backend backend) { this.backend = backend; }

    public boolean isCleanupEnabled() { return cleanupEnabled; }
    public void setCleanupEnabled(boolean cleanupEnabled) { this.cleanupEnabled = cleanupEnabled; }

    public String getCleanupCron() { return cleanupCron; }
    public void setCleanupCron(String cleanupCron) { this.cleanupCron = cleanupCron; }

    public boolean isStoreBody() { return storeBody; }
    public void setStoreBody(boolean storeBody) { this.storeBody = storeBody; }

    public boolean isStoreHeaders() { return storeHeaders; }
    public void setStoreHeaders(boolean storeHeaders) { this.storeHeaders = storeHeaders; }

    public boolean isCompressBody() { return compressBody; }
    public void setCompressBody(boolean compressBody) { this.compressBody = compressBody; }

    public int getLeaseHeartbeatSeconds() { return leaseHeartbeatSeconds; }
    public void setLeaseHeartbeatSeconds(int leaseHeartbeatSeconds) { this.leaseHeartbeatSeconds = leaseHeartbeatSeconds; }

    public Integer getInProgressRetryAfterSeconds() { return inProgressRetryAfterSeconds; }
    public void setInProgressRetryAfterSeconds(Integer inProgressRetryAfterSeconds) { this.inProgressRetryAfterSeconds = inProgressRetryAfterSeconds; }

    public int getInProgressRetryJitterSeconds() { return inProgressRetryJitterSeconds; }
    public void setInProgressRetryJitterSeconds(int inProgressRetryJitterSeconds) { this.inProgressRetryJitterSeconds = inProgressRetryJitterSeconds; }

    public String getDatasourceUrl() { return datasourceUrl; }
    public void setDatasourceUrl(String datasourceUrl) { this.datasourceUrl = datasourceUrl; }

    public String getDatasourceUsername() { return datasourceUsername; }
    public void setDatasourceUsername(String datasourceUsername) { this.datasourceUsername = datasourceUsername; }

    public String getDatasourcePassword() { return datasourcePassword; }
    public void setDatasourcePassword(String datasourcePassword) { this.datasourcePassword = datasourcePassword; }

    public String getDatasourceDriverClassName() { return datasourceDriverClassName; }
    public void setDatasourceDriverClassName(String datasourceDriverClassName) { this.datasourceDriverClassName = datasourceDriverClassName; }

    public String getRedisHost() { return redisHost; }
    public void setRedisHost(String redisHost) { this.redisHost = redisHost; }

    public int getRedisPort() { return redisPort; }
    public void setRedisPort(int redisPort) { this.redisPort = redisPort; }

    public String getRedisPassword() { return redisPassword; }
    public void setRedisPassword(String redisPassword) { this.redisPassword = redisPassword; }

    public int getRedisDatabase() { return redisDatabase; }
    public void setRedisDatabase(int redisDatabase) { this.redisDatabase = redisDatabase; }

    public int getRedisTimeout() { return redisTimeout; }
    public void setRedisTimeout(int redisTimeout) { this.redisTimeout = redisTimeout; }

    public String getRedactHeaders() { return redactHeaders; }
    public void setRedactHeaders(String redactHeaders) { this.redactHeaders = redactHeaders; }
}
