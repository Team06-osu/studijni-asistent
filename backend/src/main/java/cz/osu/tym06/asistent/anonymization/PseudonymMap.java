package cz.osu.tym06.asistent.anonymization;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mapa znacek pro vratnou anonymizaci (krok 3 a 7 pipeline).
 *
 * <p>Kazdy osobni udaj se v textu pro AI nahradi znackou {@code [OSOBA_1]}, {@code [EMAIL_1]}...
 * Stejna osoba dostane vzdy stejnou znacku, i ve sklonovanem tvaru ("Smolka" / "Smolkovi"),
 * takze AI pozna, ze jde o tutez osobu. Po odpovedi AI se znacky nahradi zpet puvodnimi hodnotami
 * ({@link #restore(String)}).
 *
 * <p>Mapa zije jen v pameti po dobu zpracovani jednoho e-mailu a do AI nikdy neodchazi (FR-19).
 * Jedna instance = jeden e-mail (predmet + telo sdileji znacky). Neni thread-safe.
 */
public final class PseudonymMap {

    /** [OSOBA_1], [EMAIL_12]... - tak, jak je AI muze vratit (pripadne s mezerami uvnitr zavorek). */
    static final Pattern TOKEN = Pattern.compile("\\[\\s*([A-Z_]+?)_(\\d+)\\s*]");

    private final Map<String, String> tokenToValue = new LinkedHashMap<>();
    private final Map<String, String> keyToToken = new HashMap<>();
    private final Map<String, Integer> counters = new HashMap<>();
    private final Map<PiiType, Integer> typeCounts = new EnumMap<>(PiiType.class);

    /**
     * Znacka pro nalezeny udaj. Stejny udaj (podle normalizovaneho klice) dostane stejnou znacku.
     *
     * @param type  druh udaje
     * @param value puvodni text v e-mailu ("Pavel Smolka", "602 123 456")
     */
    public String tokenFor(PiiType type, String value) {
        if (type == PiiType.ODKAZ) {
            value = value.replaceAll("\\s+", "");     // zalomeny odkaz -> jeden radek
        }
        String label = label(type);
        String norm = normalize(type, value);
        String key = label + ":" + norm;
        String existing = keyToToken.get(key);
        if (existing == null && "OSOBA".equals(label)) {
            existing = similarPerson(norm);
        }
        if (existing != null) {
            keyToToken.putIfAbsent(key, existing);
            return existing;
        }
        int n = counters.merge(label, 1, Integer::sum);
        String token = "[" + label + "_" + n + "]";
        keyToToken.put(key, token);
        tokenToValue.put(token, value);
        typeCounts.merge(type, 1, Integer::sum);
        return token;
    }

    /**
     * Doplni puvodni hodnoty zpet do textu od AI. Znacky, ktere mapa nezna (AI si je vymyslela),
     * zustanou beze zmeny - nic se nedoplni "naslepo".
     */
    public String restore(String text) {
        if (text == null || text.isEmpty() || tokenToValue.isEmpty()) {
            return text;
        }
        Matcher m = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = tokenToValue.get("[" + m.group(1) + "_" + m.group(2) + "]");
            m.appendReplacement(out, Matcher.quoteReplacement(value != null ? value : m.group()));
        }
        m.appendTail(out);
        return out.toString();
    }

    /**
     * Druha kontrola pred odeslanim do AI (fail-closed): kdyz se jmeno nebo adresa, ktere uz mapa zna,
     * objevi v textu jeste jednou a anonymizace je tam neskryla (napr. "Holub prednasku zrusil."
     * na zacatku vety), nahradi se tou samou znackou.
     */
    public String sweep(String text) {
        if (text == null || text.isEmpty() || tokenToValue.isEmpty()) {
            return text;
        }
        String result = text;
        for (var e : tokenToValue.entrySet()) {
            String token = e.getKey();
            String value = e.getValue();
            if (token.startsWith("[OSOBA_")) {
                for (String word : value.split("\\s+")) {
                    if (word.length() >= 3 && Character.isUpperCase(word.codePointAt(0))) {
                        result = Pattern.compile("(?<![\\p{L}\\[_])" + Pattern.quote(word) + "(?![\\p{L}\\]])",
                            Pattern.UNICODE_CHARACTER_CLASS).matcher(result).replaceAll(Matcher.quoteReplacement(token));
                    }
                }
            } else if (token.startsWith("[EMAIL_") || token.startsWith("[TELEFON_") || token.startsWith("[RODNE_CISLO_")
                || token.startsWith("[ODKAZ_")) {
                result = result.replace(value, token);
            }
        }
        return result;
    }

    /**
     * Znacka odkazu -> jen domena ("[ODKAZ_1]" -> "moodle.osu.cz"). Domena neni osobni udaj a AI z ni
     * pozna, o jaky odkaz jde (Moodle, Teams, odhlaseni newsletteru); cesta a parametry do AI neodchazi.
     */
    public Map<String, String> linkDomains() {
        Map<String, String> out = new LinkedHashMap<>();
        for (var e : tokenToValue.entrySet()) {
            if (e.getKey().startsWith("[ODKAZ_")) {
                Matcher m = DOMAIN.matcher(e.getValue());
                out.put(e.getKey(), m.find() ? m.group(1).toLowerCase(Locale.ROOT) : "?");
            }
        }
        return out;
    }

    private static final Pattern DOMAIN = Pattern.compile("^(?:https?://)?(?:[^@/?#]*@)?([^/:?#]+)");

    /** Pocet znacek (ruznych udaju). */
    public int size() {
        return tokenToValue.size();
    }

    /** Pocet ruznych udaju podle typu. */
    public Map<PiiType, Integer> counts() {
        return Collections.unmodifiableMap(typeCounts);
    }

    /** Znacka -> puvodni hodnota (jen pro testy a ladeni, nikdy se neposila do AI). */
    public Map<String, String> entries() {
        return Collections.unmodifiableMap(tokenToValue);
    }

    /**
     * Sklonovany tvar uz zname osoby: kmeny se lisi jen koncovkou ("smolk" / "smolkov" z "Smolkovi").
     * Stejne pravidlo jako v RegexAnonymizer.findKnownNames (kmen + max. 4 znaky).
     */
    private String similarPerson(String stem) {
        for (var e : keyToToken.entrySet()) {
            if (!e.getKey().startsWith("OSOBA:")) {
                continue;
            }
            String other = e.getKey().substring("OSOBA:".length());
            String shorter = stem.length() <= other.length() ? stem : other;
            String longer = stem.length() <= other.length() ? other : stem;
            if (shorter.length() >= 4 && longer.startsWith(shorter) && longer.length() - shorter.length() <= 4) {
                return e.getValue();
            }
        }
        return null;
    }

    /** Popisek znacky. MOZNE_JMENO je pro AI taky osoba - jen jsme si jisti mene. */
    private static String label(PiiType type) {
        return type == PiiType.MOZNE_JMENO ? "OSOBA" : type.name();
    }

    /**
     * Klic pro rozpoznani stejneho udaje: u jmen kmen posledniho slova bez diakritiky
     * ("Pavel Smolka" a "Smolkovi" -> "smolk"), u telefonu a rodnych cisel jen cislice.
     */
    private static String normalize(PiiType type, String value) {
        return switch (type) {
            case OSOBA, MOZNE_JMENO -> {
                String[] words = value.strip().split("\\s+");
                yield RegexAnonymizer.stem(RegexAnonymizer.stripDiacritics(words[words.length - 1]));
            }
            case TELEFON, RODNE_CISLO -> {
                String digits = value.replaceAll("\\D", "");
                yield digits.length() > 9 ? digits.substring(digits.length() - 9) : digits;
            }
            case ODKAZ -> value;     // v URL zalezi na velikosti pismen
            default -> value.strip().toLowerCase(Locale.ROOT);
        };
    }
}
