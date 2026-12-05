package cz.osu.tym06.asistent.ai;

import java.time.Duration;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vyber poskytovatele AI podle {@code app.ai.provider} (anthropic | openai | mock).
 * Klice se ctou z backend/.env (nikdy se necommituji).
 */
@Configuration
public class AiConfig {

    @Bean
    AiClient aiClient(@Value("${app.ai.provider:mock}") String provider,
                      @Value("${app.ai.model:}") String model,
                      @Value("${app.ai.api-key:}") String apiKey,
                      @Value("${app.ai.base-url:}") String baseUrl,
                      @Value("${app.ai.json-mode:true}") boolean jsonMode,
                      @Value("${app.ai.max-tokens:1500}") int maxTokens,
                      @Value("${app.ai.timeout-seconds:20}") int timeoutSeconds,
                      JsonMapper json) {
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        return switch (provider.strip().toLowerCase(Locale.ROOT)) {
            case "anthropic", "claude" -> new AnthropicClaudeClient(
                required(apiKey, "AI_API_KEY"), orDefault(model, "claude-haiku-5-5"), maxTokens, timeout);
            case "openai", "gemini", "deepseek", "openrouter" -> new OpenAiCompatibleClient(
                orDefault(baseUrl, "https://generativelanguage.googleapis.com/v1beta/openai"),
                required(apiKey, "AI_API_KEY"), orDefault(model, "gemini-3.1-flash-lite"), jsonMode, maxTokens, timeout);
            case "mock" -> new MockAiClient(json);
            default -> throw new IllegalStateException(
                "Neznámý app.ai.provider '" + provider + "' (povoleno: anthropic, openai, mock)");
        };
    }

    @Bean
    PromptBuilder promptBuilder(@Value("${app.ai.summary-language:česky}") String summaryLanguage) {
        return new PromptBuilder(summaryLanguage);
    }

    @Bean
    AiResponseParser aiResponseParser(JsonMapper json) {
        return new AiResponseParser(json);
    }

    private static String required(String value, String envName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Chybí API klíč pro AI: nastavte proměnnou " + envName
                + " (lokálně v backend/.env, v Google Cloudu ze Secret Manageru), nebo AI_PROVIDER=mock.");
        }
        return value.strip();
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }
}
