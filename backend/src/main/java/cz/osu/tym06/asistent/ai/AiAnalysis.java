package cz.osu.tym06.asistent.ai;

import java.util.function.UnaryOperator;

/**
 * Validovana odpoved AI (krok 6). Texty mohou obsahovat znacky [OSOBA_1]... -
 * puvodni hodnoty se doplni az v kroku 7 ({@link #map(UnaryOperator)}).
 *
 * @param confidence jistota AI 0-1
 * @param summary    shrnuti 1-2 vety
 */
public record AiAnalysis(MailCategory category, Importance importance, double confidence, String summary,
                         Details details) {

    /**
     * Podrobnosti vytazene ze zpravy. Kazde pole muze byt null (ve zprave neni).
     *
     * @param course       predmet / kurz ("Databázové systémy", "KIP/7DZDB")
     * @param originalTime puvodni termin ("úterý 25. 11. 10:00")
     * @param newTime      novy termin pri presunu
     * @param place        mistnost / misto / online
     * @param person       kdo zpravu poslal nebo koho se tyka (obvykle znacka [OSOBA_1])
     * @param action       co ma student udelat
     * @param deadline     do kdy
     * @param link         nejdulezitejsi odkaz pro studenta (od AI prijde znacka [ODKAZ_1], po doplneni URL)
     */
    public record Details(String course, String originalTime, String newTime, String place, String person,
                          String action, String deadline, String link) {

        public static final Details EMPTY = new Details(null, null, null, null, null, null, null, null);

        Details map(UnaryOperator<String> f) {
            return new Details(f.apply(course), f.apply(originalTime), f.apply(newTime), f.apply(place),
                f.apply(person), f.apply(action), f.apply(deadline), f.apply(link));
        }
    }

    /** Stejna analyza s upravenymi texty (napr. doplnena jmena zpet). */
    public AiAnalysis map(UnaryOperator<String> f) {
        return new AiAnalysis(category, importance, confidence, f.apply(summary), details.map(f));
    }
}
