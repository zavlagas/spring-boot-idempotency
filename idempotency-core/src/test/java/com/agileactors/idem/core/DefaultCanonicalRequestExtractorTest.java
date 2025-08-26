package com.agileactors.idem.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultCanonicalRequestExtractorTest {

    @Mock
    private HttpServletRequest request;

    private DefaultCanonicalRequestExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new DefaultCanonicalRequestExtractor();
    }

    @Test
    void shouldReturnEmptyArrayForNullBody() {
        byte[] result = extractor.canonicalBody(request, null);
        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnEmptyArrayForEmptyBody() {
        byte[] result = extractor.canonicalBody(request, new byte[0]);
        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnRawBodyForNonJsonContent() {
        // Given
        String nonJsonContent = "plain text content";
        byte[] rawBody = nonJsonContent.getBytes();
        when(request.getContentType()).thenReturn("text/plain");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        assertThat(result).isEqualTo(rawBody);
    }

    @Test
    void shouldReturnRawBodyForNullContentType() {
        // Given
        String nonJsonContent = "some content";
        byte[] rawBody = nonJsonContent.getBytes();
        when(request.getContentType()).thenReturn(null);

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        assertThat(result).isEqualTo(rawBody);
    }

    @Test
    void shouldCanonicalizeJsonWithDifferentSpacing() {
        // Given
        String jsonWithSpacing = """
            {
                "name": "John",
                "age": 30,
                "city": "New York"
            }
            """;
        String jsonCompact = "{\"name\":\"John\",\"age\":30,\"city\":\"New York\"}";
        byte[] rawBody = jsonWithSpacing.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        String resultString = new String(result);
        assertThat(resultString).isEqualTo("{\"age\":30,\"city\":\"New York\",\"name\":\"John\"}");
    }

    @Test
    void shouldCanonicalizeJsonWithDifferentKeyOrder() {
        // Given
        String jsonWithOrder1 = "{\"b\":2,\"a\":1,\"c\":3}";
        String jsonWithOrder2 = "{\"a\":1,\"c\":3,\"b\":2}";
        byte[] rawBody1 = jsonWithOrder1.getBytes();
        byte[] rawBody2 = jsonWithOrder2.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result1 = extractor.canonicalBody(request, rawBody1);
        byte[] result2 = extractor.canonicalBody(request, rawBody2);

        // Then
        String resultString1 = new String(result1);
        String resultString2 = new String(result2);
        assertThat(resultString1).isEqualTo(resultString2);
        assertThat(resultString1).isEqualTo("{\"a\":1,\"b\":2,\"c\":3}");
    }

    @Test
    void shouldHandleJsonArrayContent() {
        // Given
        String jsonArray = "[1, 2, 3]";
        byte[] rawBody = jsonArray.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        String resultString = new String(result);
        assertThat(resultString).isEqualTo("[1,2,3]");
    }

    @Test
    void shouldHandleNestedJsonObjects() {
        // Given
        String nestedJson = """
            {
                "user": {
                    "profile": {
                        "name": "John",
                        "age": 30
                    },
                    "settings": {
                        "theme": "dark",
                        "notifications": true
                    }
                }
            }
            """;
        byte[] rawBody = nestedJson.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        String resultString = new String(result);
        // Keys should be sorted alphabetically
        assertThat(resultString).contains("\"profile\"");
        assertThat(resultString).contains("\"settings\"");
        assertThat(resultString).contains("\"user\"");
        assertThat(resultString).doesNotContain("\n");
        assertThat(resultString).doesNotContain(" ");
    }

    @Test
    void shouldHandleJsonWithNumbersAndBooleans() {
        // Given
        String jsonWithTypes = "{\"count\": 42, \"enabled\": true, \"score\": 3.14}";
        byte[] rawBody = jsonWithTypes.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        String resultString = new String(result);
        assertThat(resultString).isEqualTo("{\"count\":42,\"enabled\":true,\"score\":3.14}");
    }

    @Test
    void shouldHandleMalformedJsonGracefully() {
        // Given
        String malformedJson = "{\"name\": \"John\", \"age\": 30,}"; // trailing comma
        byte[] rawBody = malformedJson.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = extractor.canonicalBody(request, rawBody);

        // Then
        assertThat(result).isEqualTo(rawBody); // Should return raw bytes for malformed JSON
    }

    @Test
    void shouldRecognizeVariousJsonContentTypes() {
        // Given
        String jsonContent = "{\"test\": true}";
        byte[] rawBody = jsonContent.getBytes();
        
        String[] jsonContentTypes = {
            "application/json",
            "text/json",
            "application/vnd.api+json",
            "application/ld+json"
        };

        for (String contentType : jsonContentTypes) {
            when(request.getContentType()).thenReturn(contentType);

            // When
            byte[] result = extractor.canonicalBody(request, rawBody);

            // Then
            String resultString = new String(result);
            assertThat(resultString).isEqualTo("{\"test\":true}");
        }
    }

    @Test
    void shouldHandleCustomObjectMapper() {
        // Given
        ObjectMapper customMapper = new ObjectMapper();
        DefaultCanonicalRequestExtractor customExtractor = new DefaultCanonicalRequestExtractor(customMapper);
        
        String jsonContent = "{\"test\": true}";
        byte[] rawBody = jsonContent.getBytes();
        when(request.getContentType()).thenReturn("application/json");

        // When
        byte[] result = customExtractor.canonicalBody(request, rawBody);

        // Then
        String resultString = new String(result);
        assertThat(resultString).isEqualTo("{\"test\":true}");
        assertThat(customExtractor.getObjectMapper()).isSameAs(customMapper);
    }
}
