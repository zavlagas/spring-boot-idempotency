package com.agileactors.idem.starter;

import com.agileactors.idem.core.*;
import com.agileactors.idem.spec.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test for IdempotencyAutoConfiguration to verify bean creation.
 */
class IdempotencyAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(IdempotencyAutoConfiguration.class));

    @Test
    void shouldCreateDefaultBeans() {
        contextRunner
                .withUserConfiguration(TestConfig.class)
                .run(context -> {
                    // Verify core beans are created
                    assertThat(context).hasSingleBean(ClockProvider.class);
                    assertThat(context).hasSingleBean(CanonicalRequestExtractor.class);
                    assertThat(context).hasSingleBean(CanonicalResponseExtractor.class);
                    assertThat(context).hasSingleBean(RequestHasher.class);
                    assertThat(context).hasSingleBean(HeaderRedactor.class);
                    assertThat(context).hasSingleBean(ResponseSnapshotter.class);
                    assertThat(context).hasSingleBean(ScheduledExecutorService.class);
                    
                    // Verify filter registration
                    assertThat(context).hasSingleBean(FilterRegistrationBean.class);
                });
    }

    @Test
    void shouldNotCreateAspectWithoutBackend() {
        contextRunner
                .withUserConfiguration(TestConfig.class)
                .run(context -> {
                    // The aspect should not be created without a backend
                    assertThat(context).doesNotHaveBean(IdempotencyAspect.class);
                });
    }

    @Test
    void shouldCreateAspectWithBackend() {
        contextRunner
                .withUserConfiguration(TestConfigWithBackend.class)
                .run(context -> {
                    // The aspect should be created when backend is available
                    assertThat(context).hasSingleBean(IdempotencyAspect.class);
                });
    }

    @Configuration
    static class TestConfig {
        // Empty configuration to test autoconfiguration
    }

    @Configuration
    static class TestConfigWithBackend {
        
        @Bean
        public IdempotencyBackend mockBackend() {
            return new IdempotencyBackend() {
                @Override
                public AcquireResult tryAcquire(String scope, String key, Duration ttl, String requestHash) {
                    return null;
                }

                @Override
                public void complete(String scope, String key, StoredSnapshot snapshot) {
                }

                @Override
                public Optional<StoredRecord> find(String scope, String key) {
                    return Optional.empty();
                }

                @Override
                public void purge(String scope, String key) {
                }

                @Override
                public void heartbeat(String scope, String key, Duration extendBy) {
                }
            };
        }
    }
}
