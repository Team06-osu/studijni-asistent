package cz.osu.tym06.asistent.anonymization;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Slovnik krestnich jmen vcetne padovych tvaru (Marek -> Marka, Markovi, Markem...).
 * Zdroj: src/main/resources/anonymization/first-names.txt
 */
public final class NameDictionary {

    private final Set<String> forms = new HashSet<>();

    private NameDictionary() {
    }

    public static NameDictionary loadDefault() {
        var dict = new NameDictionary();
        var in = NameDictionary.class.getResourceAsStream("/anonymization/first-names.txt");
        if (in == null) {
            throw new IllegalStateException("Chybi slovnik jmen anonymization/first-names.txt");
        }
        try (var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.lines()
                .map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                .forEach(dict::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return dict;
    }

    /** Pro testy. */
    public static NameDictionary of(String... names) {
        var dict = new NameDictionary();
        for (String n : names) {
            dict.add(n);
        }
        return dict;
    }

    public boolean isFirstName(String word) {
        return forms.contains(word.toLowerCase(Locale.ROOT));
    }

    private void add(String name) {
        forms.addAll(declensions(name.toLowerCase(Locale.ROOT)));
    }

    /** Hrube generovani ceskych padovych tvaru - pro hledani staci. */
    static Set<String> declensions(String n) {
        Set<String> out = new HashSet<>();
        out.add(n);
        if (n.endsWith("a")) {                       // Eva, Zuzana, Honza
            String s = n.substring(0, n.length() - 1);
            for (String suf : new String[] {"y", "e", "ě", "u", "ou", "o", "ovi", "i"}) {
                out.add(s + suf);
            }
        } else if (n.endsWith("e") || n.endsWith("ie")) {   // Marie, Lucie
            out.add(n + "m");
            out.add(n.substring(0, n.length() - 1) + "i");
        } else if (n.endsWith("í") || n.endsWith("ý")) {    // Jiří
            out.add(n + "ho");
            out.add(n + "mu");
            out.add(n + "m");
        } else if (n.endsWith("o")) {                // Ivo, Marko
            String s = n.substring(0, n.length() - 1);
            for (String suf : new String[] {"a", "ovi", "em", "u"}) {
                out.add(s + suf);
            }
        } else {                                     // Petr, Marek, Pavel, Tomáš
            String s = n;
            if (n.endsWith("ek") || n.endsWith("el") || n.endsWith("ec")) { // Marek -> Mark-, Pavel -> Pavl-
                s = n.substring(0, n.length() - 2) + n.charAt(n.length() - 1);
            }
            for (String suf : new String[] {"a", "ovi", "e", "em", "u", "i", "o"}) {
                out.add(s + suf);
                out.add(n + suf);
            }
        }
        return out;
    }
}
