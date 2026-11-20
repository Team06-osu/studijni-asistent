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
    void sweepHidesKnownNameMissedAtSentenceStart() {
        var map = new PseudonymMap();
        // "Holub" na zacatku vety anonymizace sama nenajde (znamy limit varianty A) - sweep ano
        var r = anonymizer.anonymize("Pište na kasian.holub@osu.cz.\nHolub přednášku zrušil.", Set.of(), map);
        String swept = map.sweep(r.pseudonymized());

        assertThat(swept).doesNotContain("Holub").doesNotContain("holub");
        assertThat(map.restore(swept)).contains("kasian.holub@osu.cz");
    }
}
