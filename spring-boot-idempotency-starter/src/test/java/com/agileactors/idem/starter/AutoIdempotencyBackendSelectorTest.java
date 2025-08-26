package com.agileactors.idem.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the AutoIdempotencyBackendSelector.
 */
class AutoIdempotencyBackendSelectorTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(IdempotencyAutoConfiguration.class);

    @Test
    void shouldCreateSelectorWhenBackendIsAuto() {
        contextRunner
            .withPropertyValues("idempotency.backend=AUTO")
            .run(context -> {
                assertThat(context).hasSingleBean(AutoIdempotencyBackendSelector.class);
            });
    }

    @Test
    void shouldNotCreateSelectorWhenBackendExplicitlySet() {
        contextRunner
            .withPropertyValues("idempotency.backend=POSTGRES")
            .run(context -> {
                assertThat(context).doesNotHaveBean(AutoIdempotencyBackendSelector.class);
            });
    }

    @Test
    void shouldNotCreateSelectorWhenBackendExplicitlySetToPostgres() {
        contextRunner
            .withPropertyValues("idempotency.backend=POSTGRES")
            .run(context -> {
                assertThat(context).doesNotHaveBean(AutoIdempotencyBackendSelector.class);
            });
    }

    @Test
    void shouldSelectPostgresWhenDataSourceAvailable() {
        contextRunner
            .withPropertyValues("idempotency.backend=AUTO")
            .run(context -> {
                assertThat(context).hasSingleBean(AutoIdempotencyBackendSelector.class);
                
                AutoIdempotencyBackendSelector selector = context.getBean(AutoIdempotencyBackendSelector.class);
                
                // Since the test context has a DataSource (from Spring Boot auto-configuration),
                // the selector will find PostgreSQL and not throw an exception.
                // This test verifies that the selector works correctly when a backend is available.
                AutoIdempotencyBackendSelector.BackendType selected = selector.selectBackend();
                assertThat(selected).isEqualTo(AutoIdempotencyBackendSelector.BackendType.POSTGRES);
            });
    }
}
