package com.agileactors.idem.core;

import com.agileactors.idem.spec.*;
import com.agileactors.idem.spec.AcquireResult;
import com.agileactors.idem.spec.IdempotencyBackend;
import com.agileactors.idem.spec.StoredRecord;
import com.agileactors.idem.spec.StoredSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyAspectUnitTest {

    @Mock
    private IdempotencyBackend backend;

    @Mock
    private IdempotencyProperties properties;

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

    private IdempotencyAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new IdempotencyAspect(
            backend, properties, canonicalRequestExtractor, 
            requestHasher, responseSnapshotter, clockProvider, heartbeatExecutor
        );
    }

    @Test
    void shouldResolveKeyFromHeader() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Idempotency-Key", "test-key-123");

        // When
        String key = aspect.resolveKey(request, "Idempotency-Key");

        // Then
        assertThat(key).isEqualTo("test-key-123");
    }

    @Test
    void shouldResolveScopeFromBestMatchingPattern() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/users");

        // When
        String scope = aspect.resolveScope(request);

        // Then
        assertThat(scope).isEqualTo("METHOD:/api/users");
    }

    @Test
    void shouldResolveScopeFromRequestUriWhenNoPattern() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/users");

        // When
        String scope = aspect.resolveScope(request);

        // Then
        assertThat(scope).isEqualTo("METHOD:/api/users");
    }

    @Test
    void shouldComputeRequestHashWhenExtractionSucceeds() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContent("{\"name\":\"John\"}".getBytes());
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
            .thenReturn("{\"name\":\"John\"}".getBytes());
        when(requestHasher.hash(any(), any()))
            .thenReturn("hash123");

        // When
        String hash = aspect.computeRequestHash(request);

        // Then
        assertThat(hash).isEqualTo("hash123");
        verify(canonicalRequestExtractor).canonicalBody(eq(request), any());
        verify(requestHasher).hash(eq(request), any());
    }

    @Test
    void shouldReturnNullHashWhenExtractionFails() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
            .thenThrow(new RuntimeException("Extraction failed"));

        // When
        String hash = aspect.computeRequestHash(request);

        // Then
        assertThat(hash).isNull();
    }

    @Test
    void shouldStartHeartbeatWhenEnabled() {
        // Given
        when(properties.getLeaseHeartbeatSeconds()).thenReturn(15);
        when(heartbeatExecutor.scheduleAtFixedRate(any(), eq(15L), eq(15L), any()))
            .thenReturn(mock(java.util.concurrent.ScheduledFuture.class));

        // When
        aspect.startHeartbeat("scope", "key");

        // Then
        verify(heartbeatExecutor).scheduleAtFixedRate(any(), eq(15L), eq(15L), any());
    }

    @Test
    void shouldNotStartHeartbeatWhenDisabled() {
        // Given
        when(properties.getLeaseHeartbeatSeconds()).thenReturn(0);

        // When
        aspect.startHeartbeat("scope", "key");

        // Then
        verifyNoInteractions(heartbeatExecutor);
    }

    @Test
    void shouldCreateInProgressExceptionWithRetryAfter() {
        // Given
        StoredRecord record = mock(StoredRecord.class);
        when(record.expiresAt()).thenReturn(Instant.now().minus(Duration.ofMinutes(5)));
        when(properties.getInProgressRetryAfterSeconds()).thenReturn(0);
        when(properties.getTtlSeconds()).thenReturn(86400);
        when(properties.getInProgressRetryJitterSeconds()).thenReturn(5);
        
        Clock mockClock = mock(Clock.class);
        when(mockClock.instant()).thenReturn(Instant.now());
        when(clockProvider.clock()).thenReturn(mockClock);

        // When
        IdempotencyInProgressException exception = aspect.createInProgressException(record);

        // Then
        assertThat(exception).isNotNull();
        assertThat(exception.getRetryAfterSeconds()).isNotNull();
        assertThat(exception.getRetryAfterSeconds()).isGreaterThan(0);
    }

    @Test
    void shouldReplayStoredResponse() throws Exception {
        // Given
        StoredRecord record = mock(StoredRecord.class);
        when(record.status()).thenReturn(200);
        when(record.headersJson()).thenReturn("{\"content-type\":\"application/json\"}");
        when(record.contentType()).thenReturn("application/json");
        when(record.bodyTruncated()).thenReturn(false);
        when(record.bodyBytes()).thenReturn(Optional.of("{\"message\":\"Hello\"}".getBytes()));

        MockHttpServletResponse response = new MockHttpServletResponse();

        // When
        aspect.replayStoredResponse(record, response);

        // Then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat(response.getHeader("X-Idempotency-Body-Truncated")).isNull();
        assertThat(response.getContentAsString()).contains("Hello");
    }

    @Test
    void shouldSetBodyTruncatedHeaderWhenApplicable() throws Exception {
        // Given
        StoredRecord record = mock(StoredRecord.class);
        when(record.status()).thenReturn(200);
        when(record.bodyTruncated()).thenReturn(true);
        when(record.bodyBytes()).thenReturn(Optional.empty());

        MockHttpServletResponse response = new MockHttpServletResponse();

        // When
        aspect.replayStoredResponse(record, response);

        // Then
        assertThat(response.getHeader("X-Idempotency-Body-Truncated")).isEqualTo("true");
    }

    @Test
    void shouldHandleNullValuesGracefully() throws Exception {
        // Given
        StoredRecord record = mock(StoredRecord.class);
        when(record.status()).thenReturn(null);
        when(record.bodyTruncated()).thenReturn(null);
        when(record.bodyBytes()).thenReturn(Optional.empty());

        MockHttpServletResponse response = new MockHttpServletResponse();

        // When & Then - should not throw exception
        aspect.replayStoredResponse(record, response);

        // Verify headers are set
        assertThat(response.getHeader("Idempotent-Replayed")).isEqualTo("true");
    }
}
