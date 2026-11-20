package cz.osu.tym06.asistent.ai;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Jakekoli API kompatibilni s OpenAI Chat Completions ({@code POST {base-url}/chat/completions}).
 * Staci zmenit base-url, model a klic:
 * <ul>
 *   <li>Google Gemini: https://generativelanguage.googleapis.com/v1beta/openai (free tier)</li>
 *   <li>DeepSeek: https://api.deepseek.com</li>
 *   <li>OpenAI: https://api.openai.com/v1</li>
 *   <li>OpenRouter: https://openrouter.ai/api/v1</li>
 *   <li>lokalni Ollama: http://localhost:11434/v1</li>
 * </ul>
 */
public class OpenAiCompatibleClient implements AiClient {

    private final RestClient http;
    private final String model;
    private final boolean jsonMode;
    private final int maxTokens;

    public OpenAiCompatibleClient(String baseUrl, String apiKey, String model, boolean jsonMode, int maxTokens,
                                  Duration timeout) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(timeout);
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = RestClient.builder()
            .requestFactory(factory)
            .baseUrl(base)
            .defaultHeader("Authorization", "Bearer " + apiKey)
            .build();
        this.model = model;
        this.jsonMode = jsonMode;
        this.maxTokens = maxTokens;
    }

    @Override
    public String complete(String systemPrompt, String userMessage) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
            Map.of("role", "system", "content", systemPrompt),
            Map.of("role", "user", "content", userMessage)));
        body.put("temperature", 0);
        body.put("max_tokens", maxTokens);
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        JsonNode response;
        try {
            response = http.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new AiCallException("AI API vrátilo chybu " + e.getStatusCode().value() + ": "
                + abbreviate(e.getResponseBodyAsString()), e);
        }
        JsonNode content = response == null ? null : response.path("choices").path(0).path("message").path("content");
        if (content == null || !content.isString()) {
            throw new AiCallException("AI API nevrátilo text odpovědi", null);
        }
        return content.asString();
    }

    @Override
    public String description() {
        return "openai-kompatibilní · " + model;
    }

    private static String abbreviate(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }
}
