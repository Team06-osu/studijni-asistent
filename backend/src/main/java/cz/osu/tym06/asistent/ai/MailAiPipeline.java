package cz.osu.tym06.asistent.ai;

import cz.osu.tym06.asistent.anonymization.Anonymizer;
import cz.osu.tym06.asistent.anonymization.PseudonymMap;
import cz.osu.tym06.asistent.model.AnalysisDto;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Kroky 3-7 pipeline pro jeden e-mail:
 * <ol start="3">
 *   <li>vratna anonymizace - osobni udaje -> znacky [OSOBA_1], mapa jen v pameti;</li>
 *   <li>prompt - instrukce zvlast, e-mail jako ohranicena data;</li>
 *   <li>volani AI (max. N soucasne);</li>
 *   <li>validace - nevalidni odpoved -> 1x opakovat, pak NEVYHODNOCENO;</li>
 *   <li>dozpracovani - doplneni udaju zpet za znacky, jistota &lt; 0,6 -> dulezita.</li>
 * </ol>
 * Fail-closed (FR-20): kdyz anonymizace selze, e-mail do AI vubec neodejde.
 */
@Service
public class MailAiPipeline {

    static final double LOW_CONFIDENCE = 0.6;

    private static final Logger log = LoggerFactory.getLogger(MailAiPipeline.class);

    private final Anonymizer anonymizer;
    private final PromptBuilder prompts;
    private final AiResponseParser parser;
    private final AiClient ai;
    private final Semaphore concurrency;

    public MailAiPipeline(Anonymizer anonymizer, PromptBuilder prompts, AiResponseParser parser, AiClient ai,
                          @Value("${app.ai.max-concurrent:5}") int maxConcurrent) {
        this.anonymizer = anonymizer;
        this.prompts = prompts;
        this.parser = parser;
        this.ai = ai;
        this.concurrency = new Semaphore(maxConcurrent);
    }

    /**
     * @param subject    puvodni predmet
     * @param body       puvodni text (uz ocisteny od HTML, oriznuty)
     * @param knownNames jmena a adresy z hlavicek Od/Komu a jmeno studenta - napoveda pro anonymizaci
     * @param date       datum prijeti (muze byt null)
     */
    public AnalysisDto analyze(String subject, String body, Set<String> knownNames, Instant date) {
        long started = System.nanoTime();

        // 3) Vratna anonymizace (predmet a telo sdileji znacky)
        PseudonymMap pseudonyms = new PseudonymMap();
        String sentSubject;
        String sentBody;
        try {
            sentSubject = pseudonyms.sweep(anonymizer.anonymize(subject, knownNames, pseudonyms).pseudonymized());
            sentBody = pseudonyms.sweep(anonymizer.anonymize(body, knownNames, pseudonyms).pseudonymized());
        } catch (RuntimeException e) {
            log.warn("Anonymizace selhala, e-mail se do AI neposila", e);
            return failed(null, null, pseudonyms, 0, started, "Anonymizace selhala – e-mail se do AI neodeslal.");
        }

        // 4) Prompt
        String user = prompts.user(sentSubject, sentBody, date, pseudonyms.linkDomains());

        // 5) + 6) Volani a validace, pri nevalidni odpovedi jednou znovu
        AiAnalysis analysis = null;
        String lastError = null;
        int attempts = 0;
        while (attempts < 2 && analysis == null) {
            attempts++;
            String message = attempts == 1 ? user : prompts.retry(user, lastError);
            try {
                analysis = parser.parse(call(message));
            } catch (AiResponseParser.InvalidAiResponseException e) {
                lastError = e.getMessage();
                log.info("Nevalidni odpoved AI (pokus {}): {}", attempts, lastError);
            } catch (AiCallException e) {
                log.warn("Volani AI selhalo: {}", e.getMessage());
                return failed(sentSubject, sentBody, pseudonyms, attempts, started, e.getMessage());
            }
        }
        if (analysis == null) {
            return failed(sentSubject, sentBody, pseudonyms, attempts, started,
                "AI dvakrát vrátila neplatnou odpověď (" + lastError + ").");
        }

        // 7) Dozpracovani: doplnit udaje zpet, nizka jistota -> dulezita
        AiAnalysis restored = analysis.map(pseudonyms::restore);
        boolean raise = restored.confidence() < LOW_CONFIDENCE && restored.importance() != Importance.VYSOKA;
        Importance importance = raise ? Importance.VYSOKA : restored.importance();

        return new AnalysisDto("OK", restored.category().name(), restored.category().label(), importance.name(),
            restored.confidence(), raise, restored.summary(), restored.details(), sentSubject, sentBody,
            pseudonyms.counts(), ai.description(), attempts, elapsed(started), null);
    }

    private String call(String userMessage) {
        boolean acquired = false;
        try {
            acquired = concurrency.tryAcquire(30, TimeUnit.SECONDS);
            if (!acquired) {
                throw new AiCallException("Příliš mnoho souběžných požadavků na AI, zkuste to znovu.", null);
            }
            return ai.complete(prompts.system(), userMessage);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException("Přerušeno", e);
        } catch (AiCallException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiCallException("Volání AI selhalo: " + e.getMessage(), e);
        } finally {
            if (acquired) {
                concurrency.release();
            }
        }
    }

    private AnalysisDto failed(String sentSubject, String sentBody, PseudonymMap pseudonyms, int attempts,
                               long started, String error) {
        return new AnalysisDto("NEVYHODNOCENO", null, null, Importance.VYSOKA.name(), null, true, null,
            AiAnalysis.Details.EMPTY, sentSubject, sentBody, pseudonyms.counts(), ai.description(), attempts,
            elapsed(started), error);
    }

    private static long elapsed(long started) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
    }
}
