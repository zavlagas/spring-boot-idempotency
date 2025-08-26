package com.agileactors.idem.core;

import com.agileactors.idem.spec.StoredSnapshot;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.util.Map;

/**
 * Utility class for capturing HTTP response snapshots for idempotency storage.
 * 
 * <p>This class extracts:
 * <ul>
 *   <li>HTTP status code</li>
 *   <li>Response headers (filtered and redacted)</li>
 *   <li>Response body (truncated if necessary)</li>
 *   <li>Truncation metadata</li>
 * </ul></p>
 * 
 * <p>The snapshotter works with {@link ContentCachingResponseWrapper} to ensure
 * reliable capture of response content.</p>
 */
public class ResponseSnapshotter {

    private final DefaultCanonicalResponseExtractor headerExtractor;
    private final HeaderRedactor headerRedactor;
    private final int maxBodyBytes;

    /**
     * Creates a new response snapshotter with default configuration.
     * 
     * <p>Default settings:
     * <ul>
     *   <li>Max body size: 1 MiB</li>
     *   <li>Header redaction: Authorization, Cookie, Set-Cookie</li>
     * </ul></p>
     */
    public ResponseSnapshotter() {
        this(1024 * 1024, "Authorization,Cookie,Set-Cookie");
    }

    /**
     * Creates a new response snapshotter with custom configuration.
     * 
     * @param maxBodyBytes maximum response body size in bytes
     * @param redactHeaders comma-separated list of headers to redact
     */
    public ResponseSnapshotter(int maxBodyBytes, String redactHeaders) {
        this.maxBodyBytes = maxBodyBytes;
        this.headerExtractor = new DefaultCanonicalResponseExtractor();
        this.headerRedactor = new HeaderRedactor(redactHeaders);
    }

    /**
     * Creates a new response snapshotter with custom components.
     * 
     * @param maxBodyBytes maximum response body size in bytes
     * @param headerExtractor custom header extractor
     * @param headerRedactor custom header redactor
     */
    public ResponseSnapshotter(int maxBodyBytes, 
                             DefaultCanonicalResponseExtractor headerExtractor,
                             HeaderRedactor headerRedactor) {
        this.maxBodyBytes = maxBodyBytes;
        this.headerExtractor = headerExtractor;
        this.headerRedactor = headerRedactor;
    }

    /**
     * Captures a snapshot of the HTTP response.
     * 
     * @param response the HTTP response to snapshot
     * @return a stored snapshot containing response data
     * @throws IllegalArgumentException if response is null or not a ContentCachingResponseWrapper
     */
    public StoredSnapshot snapshot(HttpServletResponse response) {
        if (response == null) {
            throw new IllegalArgumentException("Response cannot be null");
        }

        if (!(response instanceof ContentCachingResponseWrapper)) {
            throw new IllegalArgumentException("Response must be wrapped with ContentCachingResponseWrapper");
        }

        ContentCachingResponseWrapper wrappedResponse = (ContentCachingResponseWrapper) response;

        // Extract status code
        final int status = wrappedResponse.getStatus();

        // Extract and redact headers
        final Map<String, java.util.List<String>> redactedHeaders = 
            headerRedactor.redactHeaders(headerExtractor.snapshotHeaders(wrappedResponse));

        // Extract and potentially truncate body content
        final byte[] bodyBytes;
        final boolean bodyTruncated;
        byte[] originalBody = wrappedResponse.getContentAsByteArray();
        if (maxBodyBytes <= 0) {
            bodyBytes = new byte[0];
            bodyTruncated = true;
        } else if (originalBody.length > maxBodyBytes) {
            bodyBytes = java.util.Arrays.copyOf(originalBody, maxBodyBytes);
            bodyTruncated = true;
        } else {
            bodyBytes = originalBody;
            bodyTruncated = false;
        }

        // Determine content type
        final String contentType = determineContentType(wrappedResponse, redactedHeaders);

        // Create snapshot
        return new StoredSnapshot() {
            @Override
            public int status() {
                return status;
            }

            @Override
            public Map<String, java.util.List<String>> headers() {
                return redactedHeaders;
            }

            @Override
            public byte[] body() {
                return bodyBytes;
            }

            @Override
            public boolean bodyTruncated() {
                return bodyTruncated;
            }

            @Override
            public String contentType() {
                return contentType;
            }
        };
    }

    /**
     * Determines the content type of the response.
     * 
     * @param response the wrapped response
     * @param headers the redacted headers
     * @return the content type, or null if not available
     */
    private String determineContentType(ContentCachingResponseWrapper response, 
                                      Map<String, java.util.List<String>> headers) {
        // First try to get from headers
        java.util.List<String> contentTypeHeaders = headers.get("content-type");
        if (contentTypeHeaders != null && !contentTypeHeaders.isEmpty()) {
            return contentTypeHeaders.get(0);
        }

        // Fallback to response content type
        return response.getContentType();
    }

    /**
     * Adds truncation headers to a response for replay scenarios.
     * 
     * @param response the response to add headers to
     * @param bodyTruncated whether the body was truncated
     */
    public void addTruncationHeaders(HttpServletResponse response, boolean bodyTruncated) {
        if (bodyTruncated) {
            response.setHeader("X-Idempotency-Body-Truncated", "true");
        }
    }

    /**
     * Gets the maximum body size in bytes.
     * 
     * @return the maximum body size
     */
    public int getMaxBodyBytes() {
        return maxBodyBytes;
    }

    /**
     * Gets the header extractor used by this snapshotter.
     * 
     * @return the header extractor
     */
    public DefaultCanonicalResponseExtractor getHeaderExtractor() {
        return headerExtractor;
    }

    /**
     * Gets the header redactor used by this snapshotter.
     * 
     * @return the header redactor
     */
    public HeaderRedactor getHeaderRedactor() {
        return headerRedactor;
    }
}
