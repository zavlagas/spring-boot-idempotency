package com.agileactors.idem.spec;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Strategy for determining the scope of an idempotency record.
 * 
 * <p>The scope is used to partition idempotency records and prevent
 * conflicts between different endpoints or HTTP methods.</p>
 * 
 * <p>The default implementation combines the HTTP method with the
 * request pattern to create a unique scope identifier.</p>
 */
public interface ScopeStrategy {

    /**
     * Determines the scope for an HTTP request.
     * 
     * <p>The scope should be consistent for all requests to the same
     * endpoint and HTTP method. This allows the framework to properly
     * isolate idempotency records between different API endpoints.</p>
     * 
     * <p>Typical scope formats include:
     * <ul>
     *   <li>"POST /api/users" - for POST requests to user creation endpoint</li>
     *   <li>"PUT /api/users/{id}" - for PUT requests to user update endpoint</li>
     *   <li>"DELETE /api/users/{id}" - for DELETE requests to user deletion endpoint</li>
     * </ul></p>
     * 
     * @param request the HTTP request
     * @return the scope identifier for this request
     * @throws IllegalArgumentException if the request is null
     */
    String httpScope(HttpServletRequest request);
}
