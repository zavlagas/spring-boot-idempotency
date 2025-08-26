package com.agileactors.idem.spec;

import java.util.Map;

/**
 * Represents a snapshot of an HTTP response for storage.
 * 
 * <p>This interface defines the structure of response data that is stored
 * when an idempotency record is completed. The snapshot contains all
 * necessary information to replay the response for duplicate requests.</p>
 */
public interface StoredSnapshot {

    /**
     * Returns the HTTP status code of the response.
     * 
     * @return the HTTP status code
     */
    int status();

    /**
     * Returns the HTTP headers of the response.
     * 
     * <p>Headers are stored as a map where keys are header names and
     * values are lists of header values (supporting multi-value headers).</p>
     * 
     * @return the response headers
     */
    Map<String, java.util.List<String>> headers();

    /**
     * Returns the response body as a byte array.
     * 
     * <p>The body may be truncated if it exceeds storage limits.
     * The {@link #bodyTruncated()} method indicates whether truncation occurred.</p>
     * 
     * @return the response body bytes
     */
    byte[] body();

    /**
     * Indicates whether the response body was truncated during storage.
     * 
     * <p>This flag is used to inform clients that the stored response
     * may not contain the complete response body.</p>
     * 
     * @return true if the body was truncated, false otherwise
     */
    boolean bodyTruncated();

    /**
     * Returns the content type of the response.
     * 
     * <p>This value is used to set the appropriate Content-Type header
     * when replaying the stored response.</p>
     * 
     * @return the content type
     */
    String contentType();
}
