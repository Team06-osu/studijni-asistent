package cz.osu.tym06.asistent.ai;

/** Typ zpravy, ktery urcuje AI (krok 5 pipeline). */
public enum MailCategory {
    ZRUSENI_VYUKY("Zrušení výuky", "přednáška/cvičení/hodina odpadá"),
    PRESUN_VYUKY("Přesun výuky", "změna termínu, času nebo místnosti výuky, náhradní hodina"),
    ZPOZDENI("Zpoždění", "vyučující nebo student přijde později, výuka začne později"),
    OMLUVA("Omluva / nepřítomnost", "student nebo vyučující se omlouvá z výuky, nemoc, nepřítomnost"),
    UKOL_TERMIN("Úkol / termín", "zadání úkolu, odevzdání, deadline, projekt"),
    ZKOUSKA("Zkouška / zápočet", "zkouška, zápočet, test, výsledky, vypsané termíny"),
    ADMINISTRATIVA("Studijní administrativa", "studijní oddělení, IS/STAG, zápis, poplatky, stipendia, potvrzení"),
    INFORMACE("Informace / oznámení", "obecné oznámení, newsletter, akce, nabídka"),
    OSTATNI("Ostatní", "nic z výše uvedeného");

    private final String label;
    private final String description;

    MailCategory(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}
