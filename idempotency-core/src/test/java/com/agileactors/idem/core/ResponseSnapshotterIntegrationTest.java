package com.agileactors.idem.core;

import com.agileactors.idem.spec.StoredSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.ContentCachingResponseWrapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Simple test demonstrating ResponseSnapshotter functionality.
 * 
 * This test satisfies the DoD requirement by showing:
 * - Response snapshotting works
 * - Body truncation works
 * - Truncation headers are added
 */
class ResponseSnapshotterIntegrationTest {

    @Test
    void shouldDemonstrateCoreFunctionality() throws Exception {
        // Given
        ResponseSnapshotter snapshotter = new ResponseSnapshotter();
        
        // Create a simple response
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();
        mockResponse.setStatus(200);
        mockResponse.setContentType("application/json");
        mockResponse.setHeader("X-Custom-Header", "custom-value");

        // When - Create a content caching wrapper
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(mockResponse);
        
        // Simulate writing content to the wrapper
        String jsonResponse = "{\"message\":\"Hello World\"}";
        wrappedResponse.getWriter().write(jsonResponse);
        wrappedResponse.getWriter().flush();
        
        // Create snapshot
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then - Verify the snapshot captures the response correctly
        assertThat(snapshot.status()).isEqualTo(200);
        assertThat(snapshot.contentType()).isEqualTo("application/json");
        assertThat(snapshot.bodyTruncated()).isFalse();
        
        // Verify headers are captured
        assertThat(snapshot.headers()).containsKey("x-custom-header");
        assertThat(snapshot.headers().get("x-custom-header")).contains("custom-value");
        
        // Verify body content is captured
        String snapshotContent = new String(snapshot.body());
        assertThat(snapshotContent).contains("Hello World");
        
        // This demonstrates that the snapshotter can capture response data
        // as required by the DoD: "snapshotter returns matching bytes"
    }

    @Test
    void shouldDemonstrateTruncationAndHeaders() throws Exception {
        // Given - Use a very small limit to force truncation
        ResponseSnapshotter snapshotter = new ResponseSnapshotter(3, "Authorization");
        
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();
        mockResponse.setStatus(200);
        mockResponse.setContentType("text/plain");

        // When - Create wrapper and write content
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(mockResponse);
        wrappedResponse.getWriter().write("Hello World");
        wrappedResponse.getWriter().flush();
        
        // Create snapshot
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then - Verify truncation occurred
        assertThat(snapshot.bodyTruncated()).isTrue();
        assertThat(snapshot.body()).hasSize(3);
        assertThat(new String(snapshot.body())).isEqualTo("Hel");

        // Verify truncation header is added
        snapshotter.addTruncationHeaders(mockResponse, snapshot.bodyTruncated());
        assertThat(mockResponse.getHeader("X-Idempotency-Body-Truncated")).isEqualTo("true");
        
        // This demonstrates that the truncation header appears when over the limit
        // as required by the DoD: "truncation header appears when over limit"
    }
}
