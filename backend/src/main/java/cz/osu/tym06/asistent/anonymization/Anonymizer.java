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
     * @param pseudonyms  mapa znacek [OSOBA_1]... sdilena pro cely e-mail (predmet + telo),
     *                    aby stejna osoba mela vsude stejnou znacku
     */
    Result anonymize(String text, Set<String> knownNames, PseudonymMap pseudonyms);

    /** Anonymizace s vlastni (jednorazovou) mapou znacek. */
    default Result anonymize(String text, Set<String> knownNames) {
        return anonymize(text, knownNames, new PseudonymMap());
    }

    /**
     * @param text          osobni udaje nahrazene hvezdickami ("***** ******") - pro zobrazeni v dashboardu
     * @param pseudonymized osobni udaje nahrazene znackami ("[OSOBA_1]") - presne tento text odchazi do AI
     * @param counts        pocet nalezu podle typu
     */
    record Result(String text, String pseudonymized, Map<PiiType, Integer> counts) {
    }
}
