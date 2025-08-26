package com.agileactors.idem.core;

import com.agileactors.idem.spec.StoredSnapshot;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class ResponseSnapshotterTest {

    @Mock
    private DefaultCanonicalResponseExtractor headerExtractor;

    @Mock
    private HeaderRedactor headerRedactor;

    private ResponseSnapshotter snapshotter;
    private ContentCachingResponseWrapper wrappedResponse;

    @BeforeEach
    void setUp() {
        snapshotter = new ResponseSnapshotter();
        wrappedResponse = new ContentCachingResponseWrapper(new MockHttpServletResponse());
    }

    @Test
    void shouldCreateSnapshotWithDefaultConstructor() {
        // Given
        ResponseSnapshotter defaultSnapshotter = new ResponseSnapshotter();

        // Then
        assertThat(defaultSnapshotter.getMaxBodyBytes()).isEqualTo(1024 * 1024); // 1 MiB
    }

    @Test
    void shouldCreateSnapshotWithCustomMaxBodyBytes() {
        // Given
        int customMaxBytes = 512 * 1024; // 512 KiB
        ResponseSnapshotter customSnapshotter = new ResponseSnapshotter(customMaxBytes, "Authorization");

        // Then
        assertThat(customSnapshotter.getMaxBodyBytes()).isEqualTo(customMaxBytes);
    }

    @Test
    void shouldCreateSnapshotWithCustomComponents() {
        // Given
        ResponseSnapshotter customSnapshotter = new ResponseSnapshotter(1024, headerExtractor, headerRedactor);

        // Then
        assertThat(customSnapshotter.getMaxBodyBytes()).isEqualTo(1024);
    }

    @Test
    void shouldThrowExceptionForNullResponse() {
        // When & Then
        assertThatThrownBy(() -> snapshotter.snapshot(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Response cannot be null");
    }

    @Test
    void shouldThrowExceptionForNonWrappedResponse() {
        // Given
        MockHttpServletResponse nonWrappedResponse = new MockHttpServletResponse();

        // When & Then
        assertThatThrownBy(() -> snapshotter.snapshot(nonWrappedResponse))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Response must be wrapped with ContentCachingResponseWrapper");
    }

    @Test
    void shouldCaptureResponseStatus() throws Exception {
        // Given
        wrappedResponse.setStatus(201);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.status()).isEqualTo(201);
    }

    @Test
    void shouldCaptureResponseHeaders() throws Exception {
        // Given
        wrappedResponse.setHeader("Content-Type", "application/json");
        wrappedResponse.setHeader("X-Custom-Header", "custom-value");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.headers()).containsKey("content-type");
        assertThat(snapshot.headers()).containsKey("x-custom-header");
        assertThat(snapshot.headers().get("content-type")).contains("application/json");
        assertThat(snapshot.headers().get("x-custom-header")).contains("custom-value");
    }

    @Test
    void shouldCaptureResponseBody() throws Exception {
        // Given
        String bodyContent = "test response body";
        wrappedResponse.getWriter().write(bodyContent);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEqualTo(bodyContent.getBytes());
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldCaptureContentType() throws Exception {
        // Given
        wrappedResponse.setContentType("application/xml");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.contentType()).isEqualTo("application/xml");
    }

    @Test
    void shouldHandleEmptyResponseBody() throws Exception {
        // Given
        wrappedResponse.getWriter().write("");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEmpty();
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldHandleNullResponseBody() throws Exception {
        // Given
        // No body written

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEmpty();
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldTruncateBodyWhenExceedsMaxBytes() throws Exception {
        // Given
        int maxBytes = 10;
        ResponseSnapshotter smallSnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String longBody = "this is a very long response body that exceeds the limit";
        wrappedResponse.getWriter().write(longBody);

        // When
        StoredSnapshot snapshot = smallSnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(maxBytes);
        assertThat(snapshot.bodyTruncated()).isTrue();
        assertThat(new String(snapshot.body())).isEqualTo("this is a ");
    }

    @Test
    void shouldNotTruncateBodyWhenWithinLimit() throws Exception {
        // Given
        int maxBytes = 100;
        ResponseSnapshotter largeSnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String shortBody = "short body";
        wrappedResponse.getWriter().write(shortBody);

        // When
        StoredSnapshot snapshot = largeSnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEqualTo(shortBody.getBytes());
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldTruncateBodyExactlyAtLimit() throws Exception {
        // Given
        int maxBytes = 5;
        ResponseSnapshotter exactSnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String exactBody = "exact";
        wrappedResponse.getWriter().write(exactBody);

        // When
        StoredSnapshot snapshot = exactSnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(maxBytes);
        assertThat(snapshot.bodyTruncated()).isFalse();
        assertThat(new String(snapshot.body())).isEqualTo(exactBody);
    }

    @Test
    void shouldHandleLargeBodyWithinDefaultLimit() throws Exception {
        // Given
        int largeSize = 512 * 1024; // 512 KiB
        byte[] largeBody = new byte[largeSize];
        Arrays.fill(largeBody, (byte) 'A');
        wrappedResponse.getOutputStream().write(largeBody);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(largeSize);
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldHandleBodyAtDefaultLimit() throws Exception {
        // Given
        int limitSize = 1024 * 1024; // 1 MiB
        byte[] limitBody = new byte[limitSize];
        Arrays.fill(limitBody, (byte) 'B');
        wrappedResponse.getOutputStream().write(limitBody);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(limitSize);
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldAddTruncationHeaderWhenBodyTruncated() {
        // Given
        MockHttpServletResponse response = new MockHttpServletResponse();

        // When
        snapshotter.addTruncationHeaders(response, true);

        // Then
        assertThat(response.getHeader("X-Idempotency-Body-Truncated")).isEqualTo("true");
    }

    @Test
    void shouldNotAddTruncationHeaderWhenBodyNotTruncated() {
        // Given
        MockHttpServletResponse response = new MockHttpServletResponse();

        // When
        snapshotter.addTruncationHeaders(response, false);

        // Then
        assertThat(response.getHeader("X-Idempotency-Body-Truncated")).isNull();
    }

    @Test
    void shouldHandleMultipleTruncationHeaderCalls() {
        // Given
        MockHttpServletResponse response = new MockHttpServletResponse();

        // When
        snapshotter.addTruncationHeaders(response, true);
        snapshotter.addTruncationHeaders(response, false);
        snapshotter.addTruncationHeaders(response, true);

        // Then
        assertThat(response.getHeader("X-Idempotency-Body-Truncated")).isEqualTo("true");
    }

    @Test
    void shouldHandleResponseWithNoContentType() throws Exception {
        // Given
        wrappedResponse.getWriter().write("test");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.contentType()).isNull();
    }

    @Test
    void shouldHandleResponseWithEmptyContentType() throws Exception {
        // Given
        wrappedResponse.setContentType("");
        wrappedResponse.getWriter().write("test");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.contentType()).isEmpty();
    }

    @Test
    void shouldHandleResponseWithNullContentType() throws Exception {
        // Given
        wrappedResponse.setContentType(null);
        wrappedResponse.getWriter().write("test");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.contentType()).isNull();
    }

    @Test
    void shouldHandleResponseWithWhitespaceContentType() throws Exception {
        // Given
        wrappedResponse.setContentType("   ");
        wrappedResponse.getWriter().write("test");

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.contentType()).isEqualTo("   ");
    }

    @Test
    void shouldHandleResponseWithSpecialCharactersInBody() throws Exception {
        // Given
        String specialBody = "test\n\r\t\b\f\"\\";
        wrappedResponse.getWriter().write(specialBody);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEqualTo(specialBody.getBytes());
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldHandleResponseWithUnicodeCharactersInBody() throws Exception {
        // Given
        String unicodeBody = "test\u00E9\u00F1\u00FC\u4F60\u597D";
        wrappedResponse.setCharacterEncoding("UTF-8");
        wrappedResponse.getWriter().write(unicodeBody);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEqualTo(unicodeBody.getBytes("UTF-8"));
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldHandleResponseWithBinaryData() throws Exception {
        // Given
        byte[] binaryData = {0x00, 0x01, 0x02, (byte) 0xFF, (byte) 0xFE, (byte) 0xFD};
        wrappedResponse.getOutputStream().write(binaryData);

        // When
        StoredSnapshot snapshot = snapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).isEqualTo(binaryData);
        assertThat(snapshot.bodyTruncated()).isFalse();
    }

    @Test
    void shouldHandleResponseWithVerySmallMaxBytes() throws Exception {
        // Given
        int maxBytes = 1;
        ResponseSnapshotter tinySnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String body = "hello world";
        wrappedResponse.getWriter().write(body);

        // When
        StoredSnapshot snapshot = tinySnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(maxBytes);
        assertThat(snapshot.bodyTruncated()).isTrue();
        assertThat(new String(snapshot.body())).isEqualTo("h");
    }

    @Test
    void shouldHandleResponseWithZeroMaxBytes() throws Exception {
        // Given
        int maxBytes = 0;
        ResponseSnapshotter zeroSnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String body = "hello world";
        wrappedResponse.getWriter().write(body);

        // When
        StoredSnapshot snapshot = zeroSnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(0);
        assertThat(snapshot.bodyTruncated()).isTrue();
    }

    @Test
    void shouldHandleResponseWithNegativeMaxBytes() throws Exception {
        // Given
        int maxBytes = -1;
        ResponseSnapshotter negativeSnapshotter = new ResponseSnapshotter(maxBytes, "Authorization");
        String body = "hello world";
        wrappedResponse.getWriter().write(body);

        // When
        StoredSnapshot snapshot = negativeSnapshotter.snapshot(wrappedResponse);

        // Then
        assertThat(snapshot.body()).hasSize(0);
        assertThat(snapshot.bodyTruncated()).isTrue();
    }
}
