package cz.osu.tym06.asistent.anonymization;

import java.util.Map;
import java.util.Set;

/**
 * Krok 3 pipeline - anonymizace.
 * Varianta A: {@link RegexAnonymizer} (regexy + slovnik jmen).
 * Varianta B: NerAnonymizer (NameTag 3) - doplni se pozdeji, prepina se pres app.anonymizer.
 */
public interface Anonymizer {

    /**
     * @param text        text k anonymizaci (predmet nebo telo e-mailu)
     * @param knownNames  jmena, ktera uz zname z kontextu (hlavicky Od/Komu, jmeno prihlaseneho studenta)
     */
    Result anonymize(String text, Set<String> knownNames);

    /** Anonymizovany text (osobni udaje nahrazeny hvezdickami) a pocet nalezu podle typu. */
    record Result(String text, Map<PiiType, Integer> counts) {
    }
}
