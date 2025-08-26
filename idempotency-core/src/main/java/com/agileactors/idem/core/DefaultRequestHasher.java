package com.agileactors.idem.core;

import com.agileactors.idem.spec.RequestHasher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Default implementation of {@link RequestHasher} that creates deterministic
 * hashes for HTTP requests using SHA-256.
 * 
 * <p>This implementation creates a hash from:
 * <ul>
 *   <li>HTTP method</li>
 *   <li>Best matching pattern (from HandlerMapping)</li>
 *   <li>Content type</li>
 *   <li>Request body (canonicalized)</li>
 * </ul></p>
 * 
 * <p>The hash is deterministic and will produce the same result for identical
 * requests, even with different formatting or whitespace in JSON bodies.</p>
 */
public class DefaultRequestHasher implements RequestHasher {

    private static final String HASH_ALGORITHM = "SHA-256";
    private static final String NEWLINE = "\n";

    @Override
    public String hash(HttpServletRequest request, byte[] canonicalBody) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }

        try {
            // Build the input string for hashing
            String input = buildHashInput(request, canonicalBody);
            
            // Create SHA-256 hash
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            
            // Convert to lowercase hex string
            return bytesToHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed to be available in all Java implementations
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Builds the input string for hashing from request components.
     * 
     * @param request the HTTP request
     * @param canonicalBody the canonicalized request body
     * @return the string to hash
     */
    private String buildHashInput(HttpServletRequest request, byte[] canonicalBody) {
        StringBuilder input = new StringBuilder();
        
        // HTTP method
        String method = request.getMethod();
        if (method != null) {
            input.append(method.toUpperCase());
        }
        input.append(NEWLINE);
        
        // Best matching pattern
        String pattern = getBestMatchingPattern(request);
        if (pattern != null) {
            input.append(pattern);
        }
        input.append(NEWLINE);
        
        // Content type
        String contentType = request.getContentType();
        if (contentType != null) {
            input.append(contentType);
        }
        input.append(NEWLINE);
        
        // Request body (canonicalized)
        if (canonicalBody != null && canonicalBody.length > 0) {
            input.append(new String(canonicalBody, StandardCharsets.UTF_8));
        }
        
        return input.toString();
    }

    /**
     * Extracts the best matching pattern from the request attributes.
     * 
     * @param request the HTTP request
     * @return the best matching pattern, or null if not available
     */
    private String getBestMatchingPattern(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern instanceof String) {
            return (String) pattern;
        }
        
        // Fallback to request URI if pattern is not available
        return request.getRequestURI();
    }

    /**
     * Converts a byte array to a lowercase hexadecimal string.
     * 
     * @param bytes the byte array to convert
     * @return the hexadecimal string representation
     */
    private String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }
}
