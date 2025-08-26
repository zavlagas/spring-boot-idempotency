package com.agileactors.idem.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.ArrayList;

/**
 * Utility class for redacting sensitive headers from response snapshots.
 * 
 * <p>This class filters out headers that should not be stored in idempotency
 * records, such as authentication headers, cookies, and other sensitive
 * information.</p>
 * 
 * <p>Headers are matched case-insensitively for consistent filtering.</p>
 */
public class HeaderRedactor {

    private final Set<String> deniedHeaders;

    /**
     * Creates a new header redactor with the specified denied headers.
     * 
     * @param deniedHeaders comma-separated list of header names to deny
     */
    public HeaderRedactor(String deniedHeaders) {
        this.deniedHeaders = parseDeniedHeaders(deniedHeaders);
    }

    /**
     * Filters headers, removing any that are in the denied list.
     * 
     * @param headers the headers to filter
     * @return a new map containing only allowed headers
     */
    public Map<String, List<String>> redactHeaders(Map<String, List<String>> headers) {
        if (headers == null) {
            return new HashMap<>();
        }

        Map<String, List<String>> filteredHeaders = new HashMap<>();
        
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            String headerName = entry.getKey();
            List<String> headerValues = entry.getValue();
            
            if (shouldAllowHeader(headerName) && headerValues != null && !headerValues.isEmpty()) {
                filteredHeaders.put(headerName.toLowerCase(), new ArrayList<>(headerValues));
            }
        }
        
        return filteredHeaders;
    }

    /**
     * Determines whether a header should be allowed.
     * 
     * @param headerName the header name to check
     * @return true if the header should be allowed
     */
    private boolean shouldAllowHeader(String headerName) {
        if (headerName == null || headerName.trim().isEmpty()) {
            return false;
        }
        
        return !deniedHeaders.contains(headerName.toLowerCase());
    }

    /**
     * Parses a comma-separated string of denied header names.
     * 
     * @param deniedHeadersString comma-separated string of header names
     * @return set of lowercase header names
     */
    private Set<String> parseDeniedHeaders(String deniedHeadersString) {
        if (deniedHeadersString == null || deniedHeadersString.trim().isEmpty()) {
            return Set.of();
        }
        
        return Arrays.stream(deniedHeadersString.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(String::toLowerCase)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gets the set of denied headers.
     * 
     * @return an unmodifiable set of denied header names
     */
    public Set<String> getDeniedHeaders() {
        return deniedHeaders;
    }

    /**
     * Checks if a specific header is denied.
     * 
     * @param headerName the header name to check
     * @return true if the header is denied
     */
    public boolean isHeaderDenied(String headerName) {
        if (headerName == null) {
            return false;
        }
        return deniedHeaders.contains(headerName.toLowerCase());
    }
}
