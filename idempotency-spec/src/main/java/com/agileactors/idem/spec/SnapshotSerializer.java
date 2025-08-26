package com.agileactors.idem.spec;

import java.util.Map;

/**
 * Strategy for serializing and deserializing response headers.
 * 
 * <p>The snapshot serializer is responsible for converting response headers
 * between their runtime representation and a storage format (typically JSON).
 * This allows headers to be efficiently stored and later reconstructed.</p>
 * 
 * <p>Serialization should be:
 * <ul>
 *   <li>Reversible - deserialization produces identical headers</li>
 *   <li>Efficient - fast serialization and deserialization</li>
 *   <li>Compact - minimal storage overhead</li>
 *   <li>Compatible - works across different storage backends</li>
 * </ul></p>
 */
public interface SnapshotSerializer {

    /**
     * Serializes response headers to a JSON string.
     * 
     * <p>The JSON format should preserve:
     * <ul>
     *   <li>Header names (case-sensitive)</li>
     *   <li>Header values (including multi-value headers)</li>
     *   <li>Order of values within multi-value headers</li>
     * </ul></p>
     * 
     * <p>Example JSON output:
     * <pre>
     * {
     *   "Content-Type": ["application/json"],
     *   "X-Custom-Header": ["value1", "value2"]
     * }
     * </pre></p>
     * 
     * @param headers the response headers to serialize
     * @return a JSON string representation of the headers
     * @throws IllegalArgumentException if headers is null
     * @throws RuntimeException if serialization fails
     */
    String headersToJson(Map<String, java.util.List<String>> headers);

    /**
     * Deserializes response headers from a JSON string.
     * 
     * <p>The deserialization should restore:
     * <ul>
     *   <li>Original header names and values</li>
     *   <li>Multi-value header structure</li>
     *   <li>Case sensitivity of header names</li>
     * </ul></p>
     * 
     * <p>This method should be the inverse of {@link #headersToJson(Map)},
     * producing identical headers when called on the output of that method.</p>
     * 
     * @param json the JSON string to deserialize
     * @return the deserialized response headers
     * @throws IllegalArgumentException if json is null or empty
     * @throws RuntimeException if deserialization fails or produces invalid headers
     */
    Map<String, java.util.List<String>> jsonToHeaders(String json);
}
