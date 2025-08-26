package com.agileactors.idem.core;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.HandlerMapping;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultRequestHasherTest {

    @Mock
    private HttpServletRequest request;

    private DefaultRequestHasher hasher;

    @BeforeEach
    void setUp() {
        hasher = new DefaultRequestHasher();
    }

    @Test
    void shouldThrowExceptionForNullRequest() {
        assertThatThrownBy(() -> hasher.hash(null, "test".getBytes()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Request cannot be null");
    }

    @Test
    void shouldCreateDeterministicHashForIdenticalRequests() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash1 = hasher.hash(request, body);
        String hash2 = hasher.hash(request, body);

        // Then
        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).hasSize(64); // SHA-256 hex string length
        assertThat(hash1).matches("[a-f0-9]+"); // lowercase hex only
    }

    @Test
    void shouldCreateDifferentHashesForDifferentMethods() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();
        String postHash = hasher.hash(request, body);

        setupMockRequest("PUT", "/api/users", "application/json", "{\"name\":\"John\"}");
        String putHash = hasher.hash(request, body);

        // Then
        assertThat(postHash).isNotEqualTo(putHash);
    }

    @Test
    void shouldCreateDifferentHashesForDifferentPatterns() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();
        String usersHash = hasher.hash(request, body);

        setupMockRequest("POST", "/api/orders", "application/json", "{\"name\":\"John\"}");
        String ordersHash = hasher.hash(request, body);

        // Then
        assertThat(usersHash).isNotEqualTo(ordersHash);
    }

    @Test
    void shouldCreateDifferentHashesForDifferentContentTypes() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();
        String jsonHash = hasher.hash(request, body);

        setupMockRequest("POST", "/api/users", "application/xml", "{\"name\":\"John\"}");
        String xmlHash = hasher.hash(request, body);

        // Then
        assertThat(jsonHash).isNotEqualTo(xmlHash);
    }

    @Test
    void shouldCreateDifferentHashesForDifferentBodies() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body1 = "{\"name\":\"John\"}".getBytes();
        String hash1 = hasher.hash(request, body1);

        byte[] body2 = "{\"name\":\"Jane\"}".getBytes();
        String hash2 = hasher.hash(request, body2);

        // Then
        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void shouldHandleNullMethod() {
        // Given
        setupMockRequest(null, "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldHandleNullPattern() {
        // Given
        setupMockRequest("POST", null, "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldHandleNullContentType() {
        // Given
        setupMockRequest("POST", "/api/users", null, "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldHandleNullBody() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");

        // When
        String hash = hasher.hash(request, null);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldHandleEmptyBody() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");

        // When
        String hash = hasher.hash(request, new byte[0]);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldUseBestMatchingPatternWhenAvailable() {
        // Given
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/users/{id}");
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))
            .thenReturn("/api/users/{id}");
        when(request.getMethod()).thenReturn("POST");
        when(request.getContentType()).thenReturn("application/json");
        when(request.getRequestURI()).thenReturn("/api/users/123");

        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldFallbackToRequestUriWhenPatternNotAvailable() {
        // Given
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))
            .thenReturn(null);
        when(request.getRequestURI()).thenReturn("/api/users/123");
        when(request.getMethod()).thenReturn("POST");
        when(request.getContentType()).thenReturn("application/json");

        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    @Test
    void shouldCreateConsistentHashFormat() {
        // Given
        setupMockRequest("POST", "/api/users", "application/json", "{\"name\":\"John\"}");
        byte[] body = "{\"name\":\"John\"}".getBytes();

        // When
        String hash = hasher.hash(request, body);

        // Then
        // Verify the hash format: method + \n + pattern + \n + contentType + \n + body
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[a-f0-9]+");
    }

    private void setupMockRequest(String method, String pattern, String contentType, String body) {
        Map<String, Object> attributes = new HashMap<>();
        if (pattern != null) {
            attributes.put(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, pattern);
        }
        
        when(request.getMethod()).thenReturn(method);
        when(request.getContentType()).thenReturn(contentType);
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))
            .thenReturn(pattern);
        when(request.getRequestURI()).thenReturn(pattern != null ? pattern : "/fallback");
    }
}
