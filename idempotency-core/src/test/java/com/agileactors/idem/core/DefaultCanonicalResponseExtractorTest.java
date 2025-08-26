package com.agileactors.idem.core;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultCanonicalResponseExtractorTest {

    @Mock
    private HttpServletResponse response;

    private DefaultCanonicalResponseExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new DefaultCanonicalResponseExtractor();
    }

    @Test
    void shouldThrowExceptionForNullResponse() {
        assertThatThrownBy(() -> extractor.snapshotHeaders(null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Response cannot be null");
    }

    @Test
    void shouldFilterOutHopByHopHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList(
            "Connection", "Keep-Alive", "Transfer-Encoding", "Content-Type"
        ));
        when(response.getHeaders("Connection")).thenReturn(Arrays.asList("keep-alive"));
        when(response.getHeaders("Keep-Alive")).thenReturn(Arrays.asList("timeout=5, max=1000"));
        when(response.getHeaders("Transfer-Encoding")).thenReturn(Arrays.asList("chunked"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("connection");
        assertThat(result).doesNotContainKey("keep-alive");
        assertThat(result).doesNotContainKey("transfer-encoding");
        assertThat(result.get("content-type")).contains("application/json");
    }

    @Test
    void shouldFilterOutProxyHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList(
            "Proxy-Authenticate", "X-Forwarded-For", "X-Real-IP", "Content-Type"
        ));
        when(response.getHeaders("Proxy-Authenticate")).thenReturn(Arrays.asList("Basic realm=\"proxy\""));
        when(response.getHeaders("X-Forwarded-For")).thenReturn(Arrays.asList("192.168.1.1"));
        when(response.getHeaders("X-Real-IP")).thenReturn(Arrays.asList("192.168.1.2"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("proxy-authenticate");
        assertThat(result).doesNotContainKey("x-forwarded-for");
        assertThat(result).doesNotContainKey("x-real-ip");
    }

    @Test
    void shouldPreserveRegularHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList(
            "Content-Type", "Content-Length", "Cache-Control", "ETag"
        ));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));
        when(response.getHeaders("Content-Length")).thenReturn(Arrays.asList("1024"));
        when(response.getHeaders("Cache-Control")).thenReturn(Arrays.asList("no-cache"));
        when(response.getHeaders("ETag")).thenReturn(Arrays.asList("\"abc123\""));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).containsKey("content-length");
        assertThat(result).containsKey("cache-control");
        assertThat(result).containsKey("etag");
        assertThat(result.get("content-type")).contains("application/json");
        assertThat(result.get("content-length")).contains("1024");
        assertThat(result.get("cache-control")).contains("no-cache");
        assertThat(result.get("etag")).contains("\"abc123\"");
    }

    @Test
    void shouldHandleMultiValueHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("Accept", "Vary"));
        when(response.getHeaders("Accept")).thenReturn(Arrays.asList("application/json", "text/plain"));
        when(response.getHeaders("Vary")).thenReturn(Arrays.asList("Accept-Encoding", "Accept-Language"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("accept");
        assertThat(result).containsKey("vary");
        assertThat(result.get("accept")).containsExactly("application/json", "text/plain");
        assertThat(result.get("vary")).containsExactly("Accept-Encoding", "Accept-Language");
    }

    @Test
    void shouldHandleEmptyHeaderValues() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("Content-Type", "X-Empty"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));
        when(response.getHeaders("X-Empty")).thenReturn(Arrays.asList(""));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("x-empty");
    }

    @Test
    void shouldHandleNullHeaderValues() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("Content-Type", "X-Null"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));
        when(response.getHeaders("X-Null")).thenReturn(Arrays.asList((String) null));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("x-null");
    }

    @Test
    void shouldHandleEmptyHeaderNames() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("", "Content-Type"));
        when(response.getHeaders("")).thenReturn(Arrays.asList("value"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey("");
    }

    @Test
    void shouldHandleNullHeaderNames() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList(null, "Content-Type"));
        when(response.getHeaders(null)).thenReturn(Arrays.asList("value"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).doesNotContainKey(null);
    }

    @Test
    void shouldReturnEmptyMapForNoHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList());

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnEmptyMapForAllFilteredHeaders() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList(
            "Connection", "Transfer-Encoding", "Proxy-Authenticate"
        ));
        when(response.getHeaders("Connection")).thenReturn(Arrays.asList("keep-alive"));
        when(response.getHeaders("Transfer-Encoding")).thenReturn(Arrays.asList("chunked"));
        when(response.getHeaders("Proxy-Authenticate")).thenReturn(Arrays.asList("Basic realm=\"proxy\""));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldGetHopByHopHeadersList() {
        // Given
        List<String> hopByHopHeaders = DefaultCanonicalResponseExtractor.getHopByHopHeaders();

        // Then
        assertThat(hopByHopHeaders).contains("connection");
        assertThat(hopByHopHeaders).contains("keep-alive");
        assertThat(hopByHopHeaders).contains("transfer-encoding");
        assertThat(hopByHopHeaders).contains("upgrade");
        assertThat(hopByHopHeaders).isUnmodifiable();
    }

    @Test
    void shouldCreateNewMapInstance() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("Content-Type"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));

        // When
        Map<String, List<String>> result1 = extractor.snapshotHeaders(response);
        Map<String, List<String>> result2 = extractor.snapshotHeaders(response);

        // Then
        assertThat(result1).isNotSameAs(result2);
        assertThat(result1).containsKey("content-type");
        assertThat(result2).containsKey("content-type");
    }

    @Test
    void shouldHandleCaseInsensitiveHeaderNames() {
        // Given
        when(response.getHeaderNames()).thenReturn(Arrays.asList("Content-Type", "CONTENT-LENGTH"));
        when(response.getHeaders("Content-Type")).thenReturn(Arrays.asList("application/json"));
        when(response.getHeaders("CONTENT-LENGTH")).thenReturn(Arrays.asList("1024"));

        // When
        Map<String, List<String>> result = extractor.snapshotHeaders(response);

        // Then
        assertThat(result).containsKey("content-type");
        assertThat(result).containsKey("content-length");
        assertThat(result.get("content-type")).contains("application/json");
        assertThat(result.get("content-length")).contains("1024");
    }
}
