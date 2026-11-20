package cz.osu.tym06.asistent.ai;

import java.util.Locale;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Krok 6 pipeline - validace vystupu AI. Vse, co neodpovida schematu, je chyba
 * ({@link InvalidAiResponseException}) a pipeline zkusi volani jednou zopakovat.
 */
public final class AiResponseParser {

    private static final int MAX_FIELD = 600;

    private final JsonMapper json;

    public AiResponseParser(JsonMapper json) {
        this.json = json;
    }

    public AiAnalysis parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidAiResponseException("prázdná odpověď");
        }
        JsonNode root;
        try {
            root = json.readTree(extractJson(raw));
        } catch (JacksonException e) {
            throw new InvalidAiResponseException("odpověď není JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidAiResponseException("odpověď není JSON objekt");
        }

        MailCategory category = enumValue(MailCategory.class, root.path("kategorie"), "kategorie");
        Importance importance = enumValue(Importance.class, root.path("dulezitost"), "dulezitost");

        JsonNode conf = root.path("jistota");
        if (!conf.isNumber() && !(conf.isString() && conf.asString().matches("\\s*[01](?:[.,]\\d+)?\\s*"))) {
            throw new InvalidAiResponseException("chybí číslo 'jistota'");
        }
        double confidence = conf.isNumber() ? conf.asDouble() : Double.parseDouble(conf.asString().strip().replace(',', '.'));
        if (Double.isNaN(confidence) || confidence < 0 || confidence > 1) {
            throw new InvalidAiResponseException("'jistota' musí být 0 až 1");
        }

        String summary = text(root.path("shrnuti"));
        if (summary == null) {
            throw new InvalidAiResponseException("chybí 'shrnuti'");
        }

        JsonNode d = root.path("podrobnosti");
        AiAnalysis.Details details = d.isObject()
            ? new AiAnalysis.Details(text(d.path("predmet")), text(d.path("puvodni_termin")), text(d.path("novy_termin")),
                text(d.path("misto")), text(d.path("osoba")), text(d.path("ukol_pro_studenta")), text(d.path("termin_splneni")),
                text(d.path("odkaz")))
            : AiAnalysis.Details.EMPTY;

        return new AiAnalysis(category, importance, confidence, summary, details);
    }

    /** Model obcas obali JSON do ```json ... ``` nebo prida vetu navic - vezmeme prvni {...}. */
    static String extractJson(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new InvalidAiResponseException("v odpovědi chybí JSON objekt");
        }
        return raw.substring(start, end + 1);
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, JsonNode node, String field) {
        String v = node.isString() ? node.asString().strip().toUpperCase(Locale.ROOT) : "";
        try {
            return Enum.valueOf(type, v);
        } catch (IllegalArgumentException e) {
            throw new InvalidAiResponseException("neplatná hodnota '" + field + "': " + (v.isEmpty() ? "chybí" : v));
        }
    }

    /** Text pole; null, "null", "" a "-" = neuvedeno. Prilis dlouhe texty se oriznou. */
    private static String text(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        String s = node.isValueNode() ? node.asString() : node.toString();
        s = s.strip();
        if (s.isEmpty() || s.equalsIgnoreCase("null") || s.equals("-") || s.equalsIgnoreCase("neuvedeno")) {
            return null;
        }
        return s.length() > MAX_FIELD ? s.substring(0, MAX_FIELD) + "…" : s;
    }

    /** Odpoved AI neodpovida schematu. */
    public static final class InvalidAiResponseException extends RuntimeException {
        public InvalidAiResponseException(String message) {
            super(message);
        }
    }
}
