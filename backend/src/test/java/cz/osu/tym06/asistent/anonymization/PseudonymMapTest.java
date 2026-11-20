package cz.osu.tym06.asistent.anonymization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Vratna anonymizace: znacky [OSOBA_1]... a jejich doplneni zpet (krok 3 a 7). */
class PseudonymMapTest {

    private final RegexAnonymizer anonymizer =
        new RegexAnonymizer(NameDictionary.loadDefault(), AllowedWords.loadDefault());

    @Test
    void replacesPiiWithNumberedTokens() {
        var map = new PseudonymMap();
        var r = anonymizer.anonymize("Napište na jan.novak@osu.cz nebo volejte 602 123 456.", Set.of(), map);

        assertThat(r.pseudonymized()).isEqualTo("Napište na [EMAIL_1] nebo volejte [TELEFON_1].");
        assertThat(r.text()).isEqualTo("Napište na **************** nebo volejte *** *** ***.");
        assertThat(map.restore(r.pseudonymized())).isEqualTo("Napište na jan.novak@osu.cz nebo volejte 602 123 456.");
    }

    @Test
    void firstAndLastNameIsOneToken() {
        var map = new PseudonymMap();
        var r = anonymizer.anonymize("Zítra vás zastoupí Pavel Smolka.", Set.of(), map);

        assertThat(r.pseudonymized()).isEqualTo("Zítra vás zastoupí [OSOBA_1].");
        assertThat(map.entries()).containsEntry("[OSOBA_1]", "Pavel Smolka");
    }

    @Test
    void samePersonInAnotherCaseGetsSameToken() {
        var map = new PseudonymMap();
        var r = anonymizer.anonymize("Úkol pošlete Pavlu Smolkovi. Pavel Smolka ho opraví.", Set.of(), map);

        assertThat(r.pseudonymized()).isEqualTo("Úkol pošlete [OSOBA_1]. [OSOBA_1] ho opraví.");
        assertThat(map.size()).isEqualTo(1);
    }

    @Test
    void subjectAndBodyShareTokens() {
        var map = new PseudonymMap();
        var subject = anonymizer.anonymize("Konzultace s Janem Latou", Set.of(), map);
        var body = anonymizer.anonymize("Dobrý den, konzultace s Janem Latou se přesouvá.", Set.of(), map);

        assertThat(subject.pseudonymized()).isEqualTo("Konzultace s [OSOBA_1]");
        assertThat(body.pseudonymized()).contains("[OSOBA_1]").doesNotContain("Lat");
    }

    @Test
    void unknownTokensFromAiStayUntouched() {
        var map = new PseudonymMap();
        map.tokenFor(PiiType.OSOBA, "Pavel Smolka");

        assertThat(map.restore("Napsal [OSOBA_1], kopie [OSOBA_7] a [ OSOBA_1 ]."))
            .isEqualTo("Napsal Pavel Smolka, kopie [OSOBA_7] a Pavel Smolka.");
    }

    @Test
    void wholeLinkIsOneTokenAndWordsInsideAreNotNames() {
        var map = new PseudonymMap();
        // jako v e-mailu od Googlu: odkaz v <...>, zalomeny pres radek, s velkymi pismeny uvnitr
        String text = "Potvrdit nastavení\n<https://c.gle/AGSJxQyAJsaWYTldV2A20ksoxG06PvM__PkwM0tcTG_I_eTn-\n"
            + "Z8JRGG1OL7ebRIZld4X7qHQs-fD_MjaLbJzqd9GUbeoIOQkCjFUKVnaDi90Nf3d6>\n"
            + "Více na www.osu.cz/Studium/Rozvrh.";
        var r = anonymizer.anonymize(text, Set.of(), map);

        assertThat(r.pseudonymized()).isEqualTo("Potvrdit nastavení\n<[ODKAZ_1]>\nVíce na [ODKAZ_2].");
        assertThat(r.counts()).containsOnlyKeys(PiiType.ODKAZ);
        assertThat(map.entries().get("[ODKAZ_1]")).startsWith("https://c.gle/AGSJ").doesNotContain("\n").endsWith("6");
        assertThat(map.restore("Ověřte přes [ODKAZ_2]")).isEqualTo("Ověřte přes www.osu.cz/Studium/Rozvrh");
        assertThat(map.linkDomains()).containsEntry("[ODKAZ_1]", "c.gle").containsEntry("[ODKAZ_2]", "www.osu.cz");
    }

    @Test
    void emailInsideLinkIsHiddenWithTheLink() {
        var map = new PseudonymMap();
        var r = anonymizer.anonymize("Odhlásit: https://news.osu.cz/unsubscribe?email=jan.novak@osu.cz&id=7", Set.of(), map);

        assertThat(r.pseudonymized()).isEqualTo("Odhlásit: [ODKAZ_1]");
        assertThat(map.linkDomains()).containsEntry("[ODKAZ_1]", "news.osu.cz");
    }

    @Test
    void sweepHidesKnownNameMissedAtSentenceStart() {
        var map = new PseudonymMap();
        // "Holub" na zacatku vety anonymizace sama nenajde (znamy limit varianty A) - sweep ano
        var r = anonymizer.anonymize("Pište na kasian.holub@osu.cz.\nHolub přednášku zrušil.", Set.of(), map);
        String swept = map.sweep(r.pseudonymized());

        assertThat(swept).doesNotContain("Holub").doesNotContain("holub");
        assertThat(map.restore(swept)).contains("kasian.holub@osu.cz");
    }
}
