package cz.osu.tym06.asistent.model;

import cz.osu.tym06.asistent.ai.AiAnalysis;
import cz.osu.tym06.asistent.anonymization.PiiType;
import java.util.Map;

/**
 * Vysledek AI pipeline pro jeden e-mail (kroky 3-7).
 *
 * @param status          OK | NEVYHODNOCENO (AI selhala nebo dvakrat vratila nevalidni odpoved)
 * @param category        kod kategorie (ZRUSENI_VYUKY, PRESUN_VYUKY...), null pri NEVYHODNOCENO
 * @param categoryLabel   cesky popisek kategorie
 * @param importance      VYSOKA | STREDNI | NIZKA (po dozpracovani)
 * @param confidence      jistota AI 0-1
 * @param raisedImportance dulezitost zvysena dozpracovanim, protoze jistota &lt; 0,6
 * @param summary         shrnuti se jmeny doplnenymi zpet
 * @param details         podrobnosti se jmeny doplnenymi zpet
 * @param sentSubject     predmet presne tak, jak odesel do AI (se znackami)
 * @param sentBody        text presne tak, jak odesel do AI (se znackami)
 * @param pseudonyms      kolik ruznych udaju bylo nahrazeno znackou, podle typu
 * @param provider        poskytovatel a model ("anthropic · claude-haiku-5-5")
 * @param attempts        pocet volani AI (1, nebo 2 pri opakovani)
 * @param durationMs      doba zpracovani
 * @param error           duvod, proc je zprava nevyhodnocena (jinak null)
 */
public record AnalysisDto(String status, String category, String categoryLabel, String importance, Double confidence,
                          boolean raisedImportance, String summary, AiAnalysis.Details details, String sentSubject,
                          String sentBody, Map<PiiType, Integer> pseudonyms, String provider, int attempts,
                          long durationMs, String error) {
}
