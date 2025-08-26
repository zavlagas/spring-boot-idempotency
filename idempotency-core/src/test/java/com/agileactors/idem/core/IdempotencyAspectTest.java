package com.agileactors.idem.core;

import com.agileactors.idem.spec.*;
import com.agileactors.idem.spec.AcquireResult;
import com.agileactors.idem.spec.IdempotencyBackend;
import com.agileactors.idem.spec.StoredRecord;
import com.agileactors.idem.spec.StoredSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(IdempotencyAspectTest.TestController.class)
@ContextConfiguration(classes = {IdempotencyAspectTest.TestConfig.class})
class IdempotencyAspectTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IdempotencyBackend backend;

    @MockBean
    private CanonicalRequestExtractor canonicalRequestExtractor;

    @MockBean
    private RequestHasher requestHasher;

    @MockBean
    private ResponseSnapshotter responseSnapshotter;

    @MockBean
    private ClockProvider clockProvider;

    @MockBean
    private ScheduledExecutorService heartbeatExecutor;

    @MockBean
    private IdempotencyProperties properties;

    @BeforeEach
    void setUp() {
        // Setup default properties
        when(properties.getLeaseHeartbeatSeconds()).thenReturn(15);
        when(properties.getInProgressRetryAfterSeconds()).thenReturn(0);
        when(properties.getInProgressRetryJitterSeconds()).thenReturn(5);
        when(properties.getTtlSeconds()).thenReturn(86400);
    }

    @Test
    void shouldProceedNormallyWhenNoIdempotencyKey() throws Exception {
        // Given: No idempotency key in header
        String requestBody = "{\"name\":\"John\",\"age\":30}";

        // When & Then: Should proceed normally (no backend interaction)
        mockMvc.perform(post("/test")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello John"));

        // Verify no backend interaction
        verifyNoInteractions(backend);
    }

    @Test
    void shouldAcquireAndExecuteWhenKeyProvided() throws Exception {
        // Given: Valid idempotency key and successful acquisition
        String requestBody = "{\"name\":\"John\",\"age\":30}";
        String idempotencyKey = "test-key-123";
        
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
                .thenReturn(requestBody.getBytes());
        when(requestHasher.hash(any(), any()))
                .thenReturn("hash123");
        
        AcquireResult acquireResult = mock(AcquireResult.class);
        when(acquireResult.acquired()).thenReturn(true);
        when(acquireResult.existing()).thenReturn(null);
        when(backend.tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq("hash123")))
                .thenReturn(acquireResult);

        StoredSnapshot snapshot = mock(StoredSnapshot.class);
        when(responseSnapshotter.snapshot(any())).thenReturn(snapshot);

        // When & Then: Should execute method and complete
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello John"));

        // Verify backend interactions
        verify(backend).tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq("hash123"));
        verify(backend).complete(anyString(), eq(idempotencyKey), eq(snapshot));
    }

    @Test
    void shouldThrowExceptionWhenKeyMissing() throws Exception {
        // Given: Empty idempotency key
        String requestBody = "{\"name\":\"John\",\"age\":30}";

        // When & Then: Should throw IdempotencyKeyMissingException
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", "")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_MISSING"))
                .andExpect(jsonPath("$.message").value("Missing required idempotency key in header: Idempotency-Key"));
    }

    @Test
    void shouldThrowExceptionWhenKeyIsWhitespace() throws Exception {
        // Given: Whitespace-only idempotency key
        String requestBody = "{\"name\":\"John\",\"age\":30}";

        // When & Then: Should throw IdempotencyKeyMissingException
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", "   ")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_MISSING"));
    }

    @Test
    void shouldThrowInProgressExceptionWhenRequestInProgress() throws Exception {
        // Given: Request already in progress
        String requestBody = "{\"name\":\"John\",\"age\":30}";
        String idempotencyKey = "test-key-123";
        
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
                .thenReturn(requestBody.getBytes());
        when(requestHasher.hash(any(), any()))
                .thenReturn("hash123");
        
        StoredRecord inProgressRecord = mock(StoredRecord.class);
        when(inProgressRecord.state()).thenReturn(StoredRecord.State.IN_PROGRESS);
        when(inProgressRecord.expiresAt()).thenReturn(Instant.now().plus(Duration.ofMinutes(5)));
        
        AcquireResult acquireResult = mock(AcquireResult.class);
        when(acquireResult.acquired()).thenReturn(false);
        when(acquireResult.existing()).thenReturn(inProgressRecord);
        when(backend.tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq("hash123")))
                .thenReturn(acquireResult);

        // When & Then: Should throw IdempotencyInProgressException
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isTooEarly())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_IN_PROGRESS"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void shouldReplayResponseWhenRequestCompleted() throws Exception {
        // Given: Request already completed
        String requestBody = "{\"name\":\"John\",\"age\":30}";
        String idempotencyKey = "test-key-123";
        
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
                .thenReturn(requestBody.getBytes());
        when(requestHasher.hash(any(), any()))
                .thenReturn("hash123");
        
        StoredRecord completedRecord = mock(StoredRecord.class);
        when(completedRecord.state()).thenReturn(StoredRecord.State.COMPLETED);
        when(completedRecord.status()).thenReturn(200);
        when(completedRecord.contentType()).thenReturn("application/json");
        when(completedRecord.bodyBytes()).thenReturn(Optional.of("{\"message\":\"Hello John\"}".getBytes()));
        when(completedRecord.bodyTruncated()).thenReturn(false);
        when(completedRecord.requestHash()).thenReturn("hash123");
        
        AcquireResult acquireResult = mock(AcquireResult.class);
        when(acquireResult.acquired()).thenReturn(false);
        when(acquireResult.existing()).thenReturn(completedRecord);
        when(backend.tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq("hash123")))
                .thenReturn(acquireResult);

        // When & Then: Should replay stored response
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(content().string("{\"message\":\"Hello John\"}"))
                .andExpect(header().string("Idempotent-Replayed", "true"));

        // Verify no method execution
        verifyNoInteractions(responseSnapshotter);
    }

    @Test
    void shouldThrowPayloadMismatchExceptionWhenHashesDontMatch() throws Exception {
        // Given: Request completed but with different hash
        String requestBody = "{\"name\":\"John\",\"age\":30}";
        String idempotencyKey = "test-key-123";
        
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
                .thenReturn(requestBody.getBytes());
        when(requestHasher.hash(any(), any()))
                .thenReturn("different-hash");
        
        StoredRecord completedRecord = mock(StoredRecord.class);
        when(completedRecord.state()).thenReturn(StoredRecord.State.COMPLETED);
        when(completedRecord.requestHash()).thenReturn("original-hash");
        
        AcquireResult acquireResult = mock(AcquireResult.class);
        when(acquireResult.acquired()).thenReturn(false);
        when(acquireResult.existing()).thenReturn(completedRecord);
        when(backend.tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq("different-hash")))
                .thenReturn(acquireResult);

        // When & Then: Should throw IdempotencyPayloadMismatchException
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_PAYLOAD_MISMATCH"))
                .andExpect(jsonPath("$.message").value("Request payload does not match previous request with same idempotency key"));
    }

    @Test
    void shouldHandleNullRequestHashGracefully() throws Exception {
        // Given: Request with null hash (extraction failed)
        String requestBody = "{\"name\":\"John\",\"age\":30}";
        String idempotencyKey = "test-key-123";
        
        when(canonicalRequestExtractor.canonicalBody(any(), any()))
                .thenThrow(new RuntimeException("Extraction failed"));
        
        AcquireResult acquireResult = mock(AcquireResult.class);
        when(acquireResult.acquired()).thenReturn(true);
        when(acquireResult.existing()).thenReturn(null);
        when(backend.tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq(null)))
                .thenReturn(acquireResult);

        StoredSnapshot snapshot = mock(StoredSnapshot.class);
        when(responseSnapshotter.snapshot(any())).thenReturn(snapshot);

        // When & Then: Should proceed with null hash
        mockMvc.perform(post("/test")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isOk());

        // Verify backend interaction with null hash
        verify(backend).tryAcquire(anyString(), eq(idempotencyKey), any(Duration.class), eq(null));
    }

    @RestController
    @RequestMapping("/test")
    static class TestController {

        @PostMapping
        @Idempotent
        public String testMethod(@RequestBody Map<String, Object> request) {
            String name = (String) request.get("name");
            return "Hello " + name;
        }
    }

    @Configuration
    @EnableAspectJAutoProxy
    static class TestConfig {
        
        @Bean
        public IdempotencyAspect idempotencyAspect() {
            return new IdempotencyAspect(
                mock(IdempotencyBackend.class),
                mock(IdempotencyProperties.class),
                mock(CanonicalRequestExtractor.class),
                mock(RequestHasher.class),
                mock(ResponseSnapshotter.class),
                mock(ClockProvider.class),
                mock(ScheduledExecutorService.class)
            );
        }
    }
}
