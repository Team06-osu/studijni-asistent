package cz.osu.tym06.asistent.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import java.time.Duration;
import java.util.stream.Collectors;

/**
 * Claude pres oficialni Anthropic Java SDK. Vychozi model claude-haiku-5-5
 * (nejlevnejsi Claude: $0.10 / 1M vstupnich a $0.50 / 1M vystupnich tokenu).
 * Klasifikace e-mailu je jednoducha uloha, proto effort LOW (min. tokenu na premysleni).
 */
public class AnthropicClaudeClient implements AiClient {

    private final AnthropicClient client;
    private final String model;
    private final long maxTokens;

    public AnthropicClaudeClient(String apiKey, String model, int maxTokens, Duration timeout) {
        this.client = AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(timeout)
            .maxRetries(1)
            .build();
        this.model = model;
        this.maxTokens = maxTokens;
    }

    @Override
    public String complete(String systemPrompt, String userMessage) {
        MessageCreateParams params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            .system(systemPrompt)
            .addUserMessage(userMessage)
            .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
            .build();
        Message response;
        try {
            response = client.messages().create(params);
        } catch (AnthropicServiceException e) {
            throw new AiCallException("Claude API vrátilo chybu " + e.statusCode() + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new AiCallException("Volání Claude API selhalo: " + e.getMessage(), e);
        }
        if (response.stopReason().map(StopReason.REFUSAL::equals).orElse(false)) {
            throw new AiCallException("Model odmítl e-mail zpracovat", null);
        }
        return response.content().stream()
            .flatMap(block -> block.text().stream())
            .map(TextBlock::text)
            .collect(Collectors.joining());
    }

    @Override
    public String description() {
        return "anthropic · " + model;
    }
}
