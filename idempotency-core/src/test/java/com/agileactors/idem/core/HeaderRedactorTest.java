package com.agileactors.idem.core;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HeaderRedactorTest {

    @Test
    void shouldRedactSpecifiedHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,Cookie,Set-Cookie");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", List.of("Bearer token123"));
        headers.put("Cookie", List.of("session=abc123"));
        headers.put("Content-Type", List.of("application/json"));
        headers.put("Set-Cookie", List.of("session=def456"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
        assertThat(result).doesNotContainKey("cookie");
        assertThat(result).doesNotContainKey("set-cookie");
        assertThat(result.get("content-type")).contains("application/json");
    }

    @Test
    void shouldHandleCaseInsensitiveHeaderNames() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,COOKIE,set-cookie");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("AUTHORIZATION", List.of("Bearer token123"));
        headers.put("Cookie", List.of("session=abc123"));
        headers.put("Set-Cookie", List.of("session=def456"));
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
        assertThat(result).doesNotContainKey("cookie");
        assertThat(result).doesNotContainKey("set-cookie");
    }

    @Test
    void shouldHandleEmptyDeniedHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", List.of("Bearer token123"));
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("authorization");
        assertThat(result).containsKey("content-type");
        assertThat(result.get("authorization")).contains("Bearer token123");
        assertThat(result.get("content-type")).contains("application/json");
    }

    @Test
    void shouldHandleNullDeniedHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor(null);
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", List.of("Bearer token123"));
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("authorization");
        assertThat(result).containsKey("content-type");
    }

    @Test
    void shouldHandleNullHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,Cookie");

        // When
        Map<String, List<String>> result = redactor.redactHeaders(null);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldHandleEmptyHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,Cookie");
        Map<String, List<String>> headers = new HashMap<>();

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldHandleHeadersWithNullValues() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", null);
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
    }

    @Test
    void shouldHandleHeadersWithEmptyValues() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", List.of());
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
    }

    @Test
    void shouldHandleHeadersWithNullValuesInList() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", Arrays.asList("Bearer token123", null, "Basic dXNlcjpwYXNz"));
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
    }

    @Test
    void shouldHandleCommaSeparatedDeniedHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization, Cookie , Set-Cookie ");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Authorization", List.of("Bearer token123"));
        headers.put("Cookie", List.of("session=abc123"));
        headers.put("Set-Cookie", List.of("session=def456"));
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("authorization");
        assertThat(result).doesNotContainKey("cookie");
        assertThat(result).doesNotContainKey("set-cookie");
    }

    @Test
    void shouldReturnUnmodifiableDeniedHeaders() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,Cookie");

        // When
        Set<String> deniedHeaders = redactor.getDeniedHeaders();

        // Then
        assertThat(deniedHeaders).contains("authorization", "cookie");
        assertThatThrownBy(() -> deniedHeaders.add("new-header"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldCheckIfHeaderIsDenied() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization,Cookie");

        // When & Then
        assertThat(redactor.isHeaderDenied("Authorization")).isTrue();
        assertThat(redactor.isHeaderDenied("authorization")).isTrue();
        assertThat(redactor.isHeaderDenied("Cookie")).isTrue();
        assertThat(redactor.isHeaderDenied("cookie")).isTrue();
        assertThat(redactor.isHeaderDenied("Content-Type")).isFalse();
        assertThat(redactor.isHeaderDenied("content-type")).isFalse();
        assertThat(redactor.isHeaderDenied(null)).isFalse();
    }

    @Test
    void shouldPreserveHeaderValues() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Content-Type", List.of("application/json"));
        headers.put("X-Custom-Header", Arrays.asList("value1", "value2"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result.get("content-type")).containsExactly("application/json");
        assertThat(result.get("x-custom-header")).containsExactly("value1", "value2");
    }

    @Test
    void shouldCreateNewMapInstance() {
        // Given
        HeaderRedactor redactor = new HeaderRedactor("Authorization");
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("Content-Type", List.of("application/json"));

        // When
        Map<String, List<String>> result = redactor.redactHeaders(headers);

        // Then
        assertThat(result).isNotSameAs(headers);
        assertThat(result).containsKey("content-type");
    }
}
