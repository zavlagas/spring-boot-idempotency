package com.agileactors.idem.starter;

import com.agileactors.idem.core.CachingFilter;
import com.agileactors.idem.core.DefaultCanonicalRequestExtractor;
import com.agileactors.idem.core.DefaultCanonicalResponseExtractor;
import com.agileactors.idem.core.DefaultRequestHasher;
import com.agileactors.idem.core.HeaderRedactor;
import com.agileactors.idem.core.IdempotencyAspect;
import com.agileactors.idem.core.IdempotencyProperties;
import com.agileactors.idem.core.ResponseSnapshotter;
import com.agileactors.idem.spec.CanonicalRequestExtractor;
import com.agileactors.idem.spec.CanonicalResponseExtractor;
import com.agileactors.idem.spec.ClockProvider;
import com.agileactors.idem.spec.IdempotencyBackend;
import com.agileactors.idem.spec.RequestHasher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.time.Clock;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Auto-configuration for Spring Boot Idempotency Starter.
 * Provides default beans for core idempotency functionality.
 * Note: Backend beans must be provided separately or will cause startup failures.
 */
@Configuration
@EnableConfigurationProperties(IdempotencyProperties.class)
public class IdempotencyAutoConfiguration {

    /**
     * Provides a system clock for idempotency operations.
     */
    @Bean
    @ConditionalOnMissingBean
    public ClockProvider clockProvider() {
        return () -> Clock.systemUTC();
    }

    /**
     * Provides a default canonical request extractor for JSON canonicalization.
     */
    @Bean
    @ConditionalOnMissingBean
    public CanonicalRequestExtractor canonicalRequestExtractor() {
        return new DefaultCanonicalRequestExtractor();
    }

    /**
     * Provides a default canonical response extractor for header snapshotting.
     */
    @Bean
    @ConditionalOnMissingBean
    public CanonicalResponseExtractor canonicalResponseExtractor() {
        return new DefaultCanonicalResponseExtractor();
    }

    /**
     * Provides a default request hasher for computing request fingerprints.
     */
    @Bean
    @ConditionalOnMissingBean
    public RequestHasher requestHasher() {
        return new DefaultRequestHasher();
    }

    /**
     * Provides a header redactor for filtering sensitive headers.
     */
    @Bean
    @ConditionalOnMissingBean
    public HeaderRedactor headerRedactor(IdempotencyProperties properties) {
        return new HeaderRedactor(properties.getRedactHeaders());
    }

    /**
     * Provides a response snapshotter for capturing response data.
     */
    @Bean
    @ConditionalOnMissingBean
    public ResponseSnapshotter responseSnapshotter(IdempotencyProperties properties) {
        return new ResponseSnapshotter(properties.getMaxBodyBytes(), properties.getRedactHeaders());
    }

    /**
     * Provides a scheduled executor service for heartbeat operations.
     */
    @Bean
    @ConditionalOnMissingBean
    public ScheduledExecutorService heartbeatExecutor() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("idempotency-heartbeat-");
        scheduler.initialize();
        return scheduler.getScheduledExecutor();
    }

    /**
     * Provides the auto backend selector when backend is set to AUTO.
     */
    @Bean
    @ConditionalOnProperty(
        prefix = "idempotency",
        name = "backend",
        havingValue = "AUTO",
        matchIfMissing = true
    )
    public AutoIdempotencyBackendSelector autoIdempotencyBackendSelector() {
        return new AutoIdempotencyBackendSelector();
    }

    /**
     * Provides the idempotency aspect for method interception.
     * Only created when IdempotencyBackend is available.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(IdempotencyBackend.class)
    public IdempotencyAspect idempotencyAspect(
            IdempotencyBackend backend,
            IdempotencyProperties properties,
            CanonicalRequestExtractor canonicalRequestExtractor,
            RequestHasher requestHasher,
            ResponseSnapshotter responseSnapshotter,
            ClockProvider clockProvider,
            ScheduledExecutorService heartbeatExecutor) {
        return new IdempotencyAspect(
                backend, properties, canonicalRequestExtractor,
                requestHasher, responseSnapshotter, clockProvider, heartbeatExecutor);
    }

    /**
     * Registers the caching filter for request/response content caching.
     * The filter runs early in the chain but after Spring's hidden filters.
     */
    @Bean
    public FilterRegistrationBean<CachingFilter> cachingFilterRegistrationBean(
            IdempotencyProperties properties) {
        FilterRegistrationBean<CachingFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new CachingFilter(properties.getMaxBodyBytes()));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 50);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
