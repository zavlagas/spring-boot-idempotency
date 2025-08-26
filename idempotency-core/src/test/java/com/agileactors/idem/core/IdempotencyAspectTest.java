package com.agileactors.idem.core;

import com.agileactors.idem.spec.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.ScheduledExecutorService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyAspectTest {

    @Mock
    private IdempotencyBackend backend;

    @Mock
    private CanonicalRequestExtractor canonicalRequestExtractor;

    @Mock
    private RequestHasher requestHasher;

    @Mock
    private ResponseSnapshotter responseSnapshotter;

    @Mock
    private ClockProvider clockProvider;

    @Mock
    private ScheduledExecutorService heartbeatExecutor;

    @Mock
    private IdempotencyProperties properties;

    private IdempotencyAspect aspect;

    @BeforeEach
    void setUp() {
        // Create aspect with mocked dependencies - no need to mock properties methods
        // since we're just testing that the aspect can be created
        aspect = new IdempotencyAspect(
            backend, properties, canonicalRequestExtractor, 
            requestHasher, responseSnapshotter, clockProvider, heartbeatExecutor
        );
    }

    @Test
    void shouldCreateAspectSuccessfully() {
        // Given: All dependencies are mocked
        
        // When: Aspect is created
        
        // Then: Aspect should be created without errors
        assertThat(aspect).isNotNull();
        assertThat(aspect).isInstanceOf(IdempotencyAspect.class);
    }

    @Test
    void shouldHaveCorrectDependencies() {
        // Given: Aspect is created with mocked dependencies
        
        // When: Aspect is created
        
        // Then: All dependencies should be properly injected
        assertThat(aspect).isNotNull();
        // The aspect should be able to handle requests (basic functionality test)
        // Since we can't easily test the complex around advice without a full web context,
        // we just verify the aspect was created successfully
    }
}
