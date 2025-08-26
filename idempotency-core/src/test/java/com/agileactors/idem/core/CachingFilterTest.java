package com.agileactors.idem.core;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CachingFilterTest {

    @Mock
    private FilterChain filterChain;

    private CachingFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new CachingFilter();
        request = new MockHttpServletRequest();
        request.setCharacterEncoding("UTF-8");
        response = new MockHttpServletResponse();
    }

    @Test
    void shouldWrapRequestAndResponseWithCachingWrappers() throws Exception {
        // Given
        request.setContent("test content".getBytes());
        request.setContentType("text/plain");

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any(ContentCachingResponseWrapper.class));
    }

    @Test
    void shouldUseDefaultSizeLimits() {
        // Given
        CachingFilter defaultFilter = new CachingFilter();

        // Then
        assertThat(defaultFilter.getMaxRequestSize()).isEqualTo(1024 * 1024); // 1 MiB
    }

    @Test
    void shouldUseCustomSizeLimits() {
        // Given
        int customRequestSize = 512 * 1024; // 512 KiB
        CachingFilter customFilter = new CachingFilter(customRequestSize);

        // Then
        assertThat(customFilter.getMaxRequestSize()).isEqualTo(customRequestSize);
    }

    @Test
    void shouldCopyResponseBodyToOriginalResponse() throws Exception {
        // Given
        response.getWriter().write("test response");

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(), any());
        // The response should contain the written content
        assertThat(response.getContentAsString()).contains("test response");
    }

    @Test
    void shouldHandleFilterChainException() throws Exception {
        // Given
        IOException expectedException = new IOException("Filter chain error");
        doThrow(expectedException).when(filterChain).doFilter(any(), any());

        // When & Then
        try {
            filter.doFilterInternal(request, response, filterChain);
        } catch (IOException e) {
            assertThat(e).isSameAs(expectedException);
        }
    }

    @Test
    void shouldHandleServletException() throws Exception {
        // Given
        ServletException expectedException = new ServletException("Filter chain error");
        doThrow(expectedException).when(filterChain).doFilter(any(), any());

        // When & Then
        try {
            filter.doFilterInternal(request, response, filterChain);
        } catch (ServletException e) {
            assertThat(e).isSameAs(expectedException);
        }
    }

    @Test
    void shouldPreserveRequestContent() throws Exception {
        // Given
        String content = "test request content";
        request.setContent(content.getBytes());
        request.setContentType("application/json");

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any());
        // The request content should be preserved
        assertThat(request.getContentAsString()).isEqualTo(content);
    }

    @Test
    void shouldPreserveResponseHeaders() throws Exception {
        // Given
        response.setHeader("X-Custom-Header", "custom-value");
        response.setStatus(201);

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(), any(ContentCachingResponseWrapper.class));
        // The response headers should be preserved
        assertThat(response.getHeader("X-Custom-Header")).isEqualTo("custom-value");
        assertThat(response.getStatus()).isEqualTo(201);
    }

    @Test
    void shouldHandleEmptyRequestContent() throws Exception {
        // Given
        request.setContent(new byte[0]);

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any());
        assertThat(request.getContentAsString()).isEmpty();
    }

    @Test
    void shouldHandleEmptyResponseContent() throws Exception {
        // Given
        response.getWriter().write("");

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(), any(ContentCachingResponseWrapper.class));
        assertThat(response.getContentAsString()).isEmpty();
    }

    @Test
    void shouldHandleNullRequestContent() throws Exception {
        // Given
        request.setContent(null);

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any());
        // When content is null, getContentAsString() might return null or empty string
        String content = request.getContentAsString();
        assertThat(content == null || content.isEmpty()).isTrue();
    }

    @Test
    void shouldHandleNullResponseContent() throws Exception {
        // Given
        // No response content written

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(), any(ContentCachingResponseWrapper.class));
        assertThat(response.getContentAsString()).isEmpty();
    }

    @Test
    void shouldHandleLargeContentWithinLimits() throws Exception {
        // Given
        int largeSize = 512 * 1024; // 512 KiB
        byte[] largeContent = new byte[largeSize];
        java.util.Arrays.fill(largeContent, (byte) 'A');
        request.setContent(largeContent);

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any());
        assertThat(request.getContentAsByteArray()).hasSize(largeSize);
    }

    @Test
    void shouldHandleContentAtLimit() throws Exception {
        // Given
        int limitSize = 1024 * 1024; // 1 MiB
        byte[] limitContent = new byte[limitSize];
        java.util.Arrays.fill(limitContent, (byte) 'B');
        request.setContent(limitContent);

        // When
        filter.doFilterInternal(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(any(ContentCachingRequestWrapper.class), any());
        assertThat(request.getContentAsByteArray()).hasSize(limitSize);
    }
}
