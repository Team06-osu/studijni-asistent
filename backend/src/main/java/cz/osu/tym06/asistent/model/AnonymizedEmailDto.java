package cz.osu.tym06.asistent.model;

import cz.osu.tym06.asistent.anonymization.PiiType;
import java.util.Map;

/**
 * Anonymizovana verze e-mailu - presne to, co by v dalsim kroku odeslo do AI
 * (jen predmet a text, bez odesilatele a priloh).
 */
public record AnonymizedEmailDto(String id, String subject, String body, Map<PiiType, Integer> counts) {
}
