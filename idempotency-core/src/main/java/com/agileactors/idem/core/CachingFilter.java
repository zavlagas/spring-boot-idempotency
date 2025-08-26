package com.agileactors.idem.core;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;

/**
 * Filter that wraps HTTP requests and responses with content-caching wrappers
 * to enable reliable capture and replay of request/response content.
 * 
 * <p>This filter ensures that:
 * <ul>
 *   <li>Request body content can be read multiple times</li>
 *   <li>Response body content can be captured for idempotency</li>
 *   <li>Content is cached early in the request lifecycle</li>
 *   <li>Wrappers are applied consistently across all requests</li>
 * </ul></p>
 * 
 * <p>The filter should be configured early in the filter chain to ensure
 * all subsequent filters and handlers can access the cached content.</p>
 */
public class CachingFilter extends OncePerRequestFilter {

    private final int maxRequestSize;

    /**
     * Creates a new caching filter with default size limits.
     * 
     * <p>Default limits:
     * <ul>
     *   <li>Request: 1 MiB (1,048,576 bytes)</li>
     * </ul></p>
     */
    public CachingFilter() {
        this(1024 * 1024);
    }

    /**
     * Creates a new caching filter with custom size limits.
     * 
     * @param maxRequestSize maximum request body size in bytes
     */
    public CachingFilter(int maxRequestSize) {
        this.maxRequestSize = maxRequestSize;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                 HttpServletResponse response, 
                                 FilterChain filterChain) throws ServletException, IOException {
        
        // Wrap request with content caching wrapper
        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request, maxRequestSize);
        
        // Wrap response with content caching wrapper
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        
        try {
            // Continue with the filter chain using wrapped request/response
            filterChain.doFilter(wrappedRequest, wrappedResponse);
        } finally {
            // Ensure response content is written to the original response
            wrappedResponse.copyBodyToResponse();
        }
    }

    /**
     * Gets the maximum request body size in bytes.
     * 
     * @return the maximum request size
     */
    public int getMaxRequestSize() {
        return maxRequestSize;
    }


}
