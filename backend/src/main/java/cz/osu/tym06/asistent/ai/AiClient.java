package cz.osu.tym06.asistent.ai;

/**
 * Volani jazykoveho modelu (krok 5). Implementace se vybira pres {@code app.ai.provider}:
 * <ul>
 *   <li>{@code anthropic} - Claude pres oficialni SDK ({@link AnthropicClaudeClient})</li>
 *   <li>{@code openai} - jakekoli OpenAI-kompatibilni API: Gemini, DeepSeek, OpenAI, Mistral, OpenRouter...
 *       ({@link OpenAiCompatibleClient})</li>
 *   <li>{@code mock} - bez AI, jednoducha pravidla; pro vyvoj a demo bez API klice ({@link MockAiClient})</li>
 * </ul>
 * Do modelu odchazi jen anonymizovany text - klient o osobnich udajich nic nevi.
 */
public interface AiClient {

    /**
     * @param systemPrompt instrukce (zvlast od dat - ochrana proti prompt injection, FR-25)
     * @param userMessage  anonymizovany e-mail jako ohranicena data
     * @return surova textova odpoved modelu (ocekava se JSON)
     */
    String complete(String systemPrompt, String userMessage);

    /** Popis pro UI, napr. "anthropic · claude-haiku-5-5". */
    String description();
}
