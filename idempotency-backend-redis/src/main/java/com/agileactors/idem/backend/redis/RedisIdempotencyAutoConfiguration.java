package com.agileactors.idem.backend.redis;

import com.agileactors.idem.spec.IdempotencyBackend;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Auto-configuration for Redis idempotency backend.
 * Only activated when idempotency.backend=redis and RedisConnectionFactory is available.
 */
@Configuration
@ConditionalOnProperty(prefix = "idempotency", name = "backend", havingValue = "redis")
@ConditionalOnClass(org.springframework.data.redis.connection.RedisConnectionFactory.class)
public class RedisIdempotencyAutoConfiguration {

    /**
     * Configuration properties for Redis backend.
     */
    @Bean
    @ConfigurationProperties(prefix = "idempotency.redis")
    public RedisIdempotencyProperties redisIdempotencyProperties() {
        return new RedisIdempotencyProperties();
    }

    /**
     * Provides the Redis idempotency backend implementation.
     * Uses the host RedisConnectionFactory by default, or creates a dedicated one if configured.
     */
    @Bean
    public IdempotencyBackend redisIdempotencyBackend(
            RedisIdempotencyProperties properties,
            RedisConnectionFactory redisConnectionFactory) {
        
        // Use dedicated RedisConnectionFactory if configured, otherwise use host one
        RedisConnectionFactory targetConnectionFactory = properties.getConnection().getHost() != null ? 
            createDedicatedConnectionFactory(properties) : redisConnectionFactory;
        
        RedisTemplate<String, String> redisTemplate = createRedisTemplate(targetConnectionFactory);
        
        return new RedisIdempotencyBackend(
            redisTemplate,
            properties.getKeyPrefix(),
            properties.getRetentionSeconds()
        );
    }

    /**
     * Creates a RedisTemplate configured for idempotency operations.
     */
    private RedisTemplate<String, String> createRedisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        
        // Use String serializers for keys and values
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new StringRedisSerializer());
        
        template.afterPropertiesSet();
        return template;
    }

    /**
     * Creates a dedicated RedisConnectionFactory for idempotency operations if configured.
     * This allows separation of concerns and different connection pools.
     */
    private RedisConnectionFactory createDedicatedConnectionFactory(RedisIdempotencyProperties properties) {
        // For now, we'll use the default RedisConnectionFactory
        // In a production environment, you might want to use RedisStandaloneConfiguration
        // with custom connection pool settings
        return null; // TODO: Implement dedicated connection factory if needed
    }
}
