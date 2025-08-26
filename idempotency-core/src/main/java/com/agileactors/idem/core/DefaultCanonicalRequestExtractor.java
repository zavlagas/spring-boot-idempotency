package com.agileactors.idem.core;

import com.agileactors.idem.spec.CanonicalRequestExtractor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.TreeMap;

/**
 * Default implementation of {@link CanonicalRequestExtractor} that provides
 * deterministic JSON canonicalization for consistent request hashing.
 * 
 * <p>This implementation:
 * <ul>
 *   <li>Reads request body from {@link ContentCachingRequestWrapper}</li>
 *   <li>Detects JSON content and applies canonicalization</li>
 *   <li>Sorts object keys alphabetically</li>
 *   <li>Removes unnecessary whitespace</li>
 *   <li>Uses consistent UTF-8 encoding</li>
 * </ul></p>
 * 
 * <p>For non-JSON content, returns the raw body bytes unchanged.</p>
 */
public class DefaultCanonicalRequestExtractor implements CanonicalRequestExtractor {

    private final ObjectMapper objectMapper;

    /**
     * Creates a new extractor with a configured ObjectMapper.
     * 
     * <p>The ObjectMapper is configured for consistent output:
     * <ul>
     *   <li>No pretty printing (compact output)</li>
     *   <li>Consistent field ordering</li>
     *   <li>UTF-8 encoding</li>
     * </ul></p>
     */
    public DefaultCanonicalRequestExtractor() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.disable(SerializationFeature.INDENT_OUTPUT);
        this.objectMapper.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
    }

    /**
     * Creates a new extractor with a custom ObjectMapper.
     * 
     * @param objectMapper the ObjectMapper to use for JSON processing
     */
    public DefaultCanonicalRequestExtractor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public byte[] canonicalBody(HttpServletRequest request, byte[] rawBody) {
        if (rawBody == null || rawBody.length == 0) {
            return new byte[0];
        }

        // Check if content is JSON
        String contentType = request.getContentType();
        if (isJsonContentType(contentType)) {
            return canonicalizeJson(rawBody);
        }

        // For non-JSON content, return raw bytes
        return rawBody;
    }

    /**
     * Determines if the content type indicates JSON content.
     * 
     * @param contentType the Content-Type header value
     * @return true if the content type indicates JSON
     */
    private boolean isJsonContentType(String contentType) {
        if (contentType == null) {
            return false;
        }
        
        String lowerContentType = contentType.toLowerCase();
        return lowerContentType.contains("application/json") ||
               lowerContentType.contains("text/json") ||
               lowerContentType.endsWith("+json");
    }

    /**
     * Canonicalizes JSON content by parsing and re-serializing with consistent formatting.
     * 
     * @param jsonBytes the raw JSON bytes
     * @return the canonicalized JSON bytes
     */
    private byte[] canonicalizeJson(byte[] jsonBytes) {
        try {
            // Parse JSON to detect structure
            JsonNode jsonNode = objectMapper.readTree(jsonBytes);
            
            // Create a new ObjectMapper specifically for canonical output
            ObjectMapper canonicalMapper = new ObjectMapper();
            canonicalMapper.disable(SerializationFeature.INDENT_OUTPUT);
            
            // Sort object keys to ensure consistent ordering
            JsonNode sortedNode = sortJsonKeys(jsonNode);
            
            // Re-serialize with consistent formatting
            return canonicalMapper.writeValueAsBytes(sortedNode);
        } catch (IOException e) {
            // If JSON parsing fails, return raw bytes
            // This handles malformed JSON gracefully
            return jsonBytes;
        }
    }

    /**
     * Recursively sorts JSON object keys to ensure consistent ordering.
     * 
     * @param node the JSON node to sort
     * @return a new JSON node with sorted keys
     */
    private JsonNode sortJsonKeys(JsonNode node) {
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            TreeMap<String, JsonNode> sortedMap = new TreeMap<>();
            
            Iterator<String> fieldNames = objectNode.fieldNames();
            while (fieldNames.hasNext()) {
                String fieldName = fieldNames.next();
                JsonNode fieldValue = objectNode.get(fieldName);
                sortedMap.put(fieldName, sortJsonKeys(fieldValue));
            }
            
            ObjectNode sortedNode = objectMapper.createObjectNode();
            sortedMap.forEach(sortedNode::set);
            return sortedNode;
        } else {
            // For arrays and primitive values, return as-is
            return node;
        }
    }

    /**
     * Gets the ObjectMapper used by this extractor.
     * 
     * @return the ObjectMapper instance
     */
    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }
}
