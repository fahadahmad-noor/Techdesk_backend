package com.techdesk.ticket.ai.client;

import com.techdesk.ticket.ai.exception.GroqLlamaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for GroqLlamaClient. The HttpClient is mocked (via the package-private test
 * constructor) so these run without any real network call — verifying request construction,
 * timeout/error translation, and response-envelope parsing in isolation.
 */
@ExtendWith(MockitoExtension.class)
class GroqLlamaClientTest {

    @Mock HttpClient httpClient;
    @Mock HttpResponse<String> httpResponse;

    private GroqLlamaClient client;

    @BeforeEach
    void setUp() {
        client = new GroqLlamaClient(httpClient);
        ReflectionTestUtils.setField(client, "apiKey", "test-groq-key");
        ReflectionTestUtils.setField(client, "model", "llama-3.3-70b-versatile");
        ReflectionTestUtils.setField(client, "maxTokens", 256);
    }

    // --- isEnabled() ---

    @Test
    @DisplayName("isEnabled — true when an API key is configured")
    void isEnabled_withKey_true() {
        assertThat(client.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("isEnabled — false when the API key is blank (feature intentionally disabled)")
    void isEnabled_blankKey_false() {
        ReflectionTestUtils.setField(client, "apiKey", "");
        assertThat(client.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("isEnabled — false when the API key is null")
    void isEnabled_nullKey_false() {
        ReflectionTestUtils.setField(client, "apiKey", null);
        assertThat(client.isEnabled()).isFalse();
    }

    // --- complete() — disabled guard ---

    @Test
    @DisplayName("complete — throws immediately when disabled, never touches the network")
    void complete_disabled_throwsWithoutNetworkCall() throws Exception {
        ReflectionTestUtils.setField(client, "apiKey", "");

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("not configured");

        verifyNoInteractions(httpClient);
    }

    // --- complete() — happy path ---

    @Test
    @DisplayName("complete — 200 response returns the model's message content")
    void complete_success_returnsContent() throws Exception {
        String responseJson = """
                {"choices":[{"message":{"content":"{\\"priority\\":\\"HIGH\\"}"}}]}
                """;
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(responseJson);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        String result = client.complete("system prompt", "user message");

        assertThat(result).isEqualTo("{\"priority\":\"HIGH\"}");
    }

    @Test
    @DisplayName("complete — sends a Bearer-authorized POST to the Groq chat completions URL")
    void complete_success_sendsCorrectRequest() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(
                "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        client.complete("system", "user");

        var captor = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());
        HttpRequest sent = captor.getValue();

        assertThat(sent.uri().toString()).isEqualTo("https://api.groq.com/openai/v1/chat/completions");
        assertThat(sent.method()).isEqualTo("POST");
        assertThat(sent.headers().firstValue("Authorization")).contains("Bearer test-groq-key");
    }

    // --- complete() — error handling ---

    @Test
    @DisplayName("complete — HTTP 429 is translated into GroqLlamaException (triggers fallback)")
    void complete_rateLimited_throws() throws Exception {
        when(httpResponse.statusCode()).thenReturn(429);
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("429");
    }

    @Test
    @DisplayName("complete — HTTP 500 is translated into GroqLlamaException")
    void complete_serverError_throws() throws Exception {
        when(httpResponse.statusCode()).thenReturn(500);
        when(httpResponse.body()).thenReturn("internal server error");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("500");
    }

    @Test
    @DisplayName("complete — network IOException is translated into GroqLlamaException")
    void complete_ioException_throws() throws Exception {
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(new IOException("connection refused"));

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("Network error");
    }

    @Test
    @DisplayName("complete — interrupted call is translated into GroqLlamaException and re-interrupts the thread")
    void complete_interrupted_throwsAndRestoresInterruptFlag() throws Exception {
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(new InterruptedException());

        try {
            assertThatThrownBy(() -> client.complete("system", "user"))
                    .isInstanceOf(GroqLlamaException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // clear the flag so it doesn't bleed into other tests
        }
    }

    @Test
    @DisplayName("complete — 200 response with no choices throws GroqLlamaException")
    void complete_noChoices_throws() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"choices\":[]}");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("no choices");
    }

    @Test
    @DisplayName("complete — 200 response with blank content throws GroqLlamaException")
    void complete_blankContent_throws() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(
                "{\"choices\":[{\"message\":{\"content\":\"\"}}]}");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("empty");
    }

    @Test
    @DisplayName("complete — malformed response envelope throws GroqLlamaException")
    void complete_malformedEnvelope_throws() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("not json at all");
        when(httpClient.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(httpResponse);

        assertThatThrownBy(() -> client.complete("system", "user"))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("Failed to parse");
    }
}
