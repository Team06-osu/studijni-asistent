package cz.osu.tym06.asistent.anonymization;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Povolena slova s velkym pismenem (Moodle, Ostrava, Korespondencni...), ktera se uprostred vety
 * NEskryvaji. Kazda polozka je zacatek slova (kmen), takze pokryje vsechny pady.
 * Zdroj: src/main/resources/anonymization/allowed-words.txt
 */
public final class AllowedWords {

    private final List<String> stems = new ArrayList<>();

    private AllowedWords() {
    }

    public static AllowedWords loadDefault() {
        var words = new AllowedWords();
        var in = AllowedWords.class.getResourceAsStream("/anonymization/allowed-words.txt");
        if (in == null) {
            throw new IllegalStateException("Chybi seznam anonymization/allowed-words.txt");
        }
        try (var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.lines()
                .map(l -> l.strip().toLowerCase(Locale.ROOT))
                .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                .forEach(words.stems::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return words;
    }

    public boolean isAllowed(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        for (String stem : stems) {
            if (lower.startsWith(stem)) {
                return true;
            }
        }
        return false;
    }
}
