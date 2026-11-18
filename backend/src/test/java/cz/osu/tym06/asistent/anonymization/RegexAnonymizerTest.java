package cz.osu.tym06.asistent.anonymization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Vstupy odpovidaji skutecnym e-mailum ze studijni posty (jmena jsou fiktivni). */
class RegexAnonymizerTest {

    private final RegexAnonymizer anonymizer =
        new RegexAnonymizer(NameDictionary.loadDefault(), AllowedWords.loadDefault());

    private String anon(String text, String... known) {
        return anonymizer.anonymize(text, Set.of(known)).text();
    }

    // ---------------------------------------------------------------- pevne formaty

    @Test
    void emailAndPhone() {
        String out = anon("Napište na jan.novak@osu.cz nebo volejte 602 123 456.");
        assertThat(out).isEqualTo("Napište na **************** nebo volejte *** *** ***.");
    }

    @Test
    void phoneFormats() {
        assertThat(anon("tel. +420 602 123 456")).isEqualTo("tel. **** *** *** ***");
        assertThat(anon("tel. 00420-602-123-456")).doesNotContain("602");
        assertThat(anon("tel. 602123456")).doesNotContain("602");
    }

    @Test
    void datesTimesAndCodesAreNotPhones() {
        String text = "Termín: středa, 18. listopadu 2026, 23.55. ZS 2026/2027 (KIP/7DZDB), od 10:00 do 12:00, 10.11.2026";
        assertThat(anon(text)).isEqualTo(text);
    }

    @Test
    void birthNumber() {
        assertThat(anon("RČ 990101/1234")).isEqualTo("RČ ***********");
    }

    @Test
    void emailInSentenceKeepsDot() {
        assertThat(anon("adresy Bogdan.Walek@osu.cz.")).endsWith("*******************.");
    }

    // ---------------------------------------------------------------- tituly a jmena

    @Test
    void titlesBeforeAndAfterName() {
        assertThat(anon("Ing. Pavel Smolka, Ph.D.")).isEqualTo("**** ***** ******, *****");
        assertThat(anon("Mgr. Ondřej Surý")).isEqualTo("**** ****** ****");
        assertThat(anon("prof. Ing. Novák Svoboda, CSc. přednáší")).isEqualTo("***** **** ***** *******, **** přednáší");
    }

    @Test
    void greetingWithName() {
        assertThat(anon("Zdravíme Akim,\n\nÚkol Korespondenční úkol č. 2 má být brzy dokončen."))
            .startsWith("Zdravíme ****,")
            .contains("Korespondenční úkol č. 2");
    }

    @Test
    void surnameBeforeFirstName() {
        assertThat(anon("Vajgl Marek is trying to reach you in Microsoft Teams"))
            .isEqualTo("***** ***** is trying to reach you in Microsoft Teams");
    }

    @Test
    void signatureAfterClosingWithKnownSender() {
        String text = """
            Tento e-mail je odeslan z portalove aplikace IS/STAG "Hromadny e-mail".

            Dobrý den,

            bohužel dnes hodina odpadá (prezenčně i vzdáleně). Potřebuji být od 18:00 připojený na konferenci IETF, uvidíme se 30.11.

            Díky, Surý""";
        String out = anon(text, "Mgr. Ondřej Surý");
        assertThat(out).doesNotContain("Surý").endsWith("Díky, ****");
        assertThat(out).contains("IS/STAG \"Hromadny e-mail\"", "konferenci IETF", "od 18:00", "30.11.");
    }

    @Test
    void closingWithoutKnownSender() {
        assertThat(anon("Díky, Surý")).isEqualTo("Díky, ****");
        assertThat(anon("Děkuji Vám za pochopení.")).isEqualTo("Děkuji Vám za pochopení.");
    }

    @Test
    void smolkaEmail() {
        String text = """
            Vážené studentky, vážení studenti,

            dovoluji si ještě doplnit informaci, která v původní pozvánce chyběla. Setkání se studentskými senátory se uskuteční ve středu 4. 11. 2026 od 10:00 do 12:00 v atriu mezi budovami L a M.

            Děkuji za pochopení a přeji příjemný den.

            Pavel Smolka""";
        String out = anon(text);
        assertThat(out).doesNotContain("Pavel", "Smolka").endsWith("***** ******");
        assertThat(out).contains("Vážené studentky, vážení studenti", "budovami L a M", "4. 11. 2026");
    }

    @Test
    void walekEmailLearnsSurnameFromAddress() {
        String text = """
            Termín jsem prodloužil do 10.11.2026.

            Děkuji za pochopení a spolupráci a přeji hezký den.

            Bogdan Walek

            Tato zpráva byla odeslána aplikací Portálu OU z emailové adresy Bogdan.Walek@osu.cz""";
        String out = anon(text);
        assertThat(out).doesNotContain("Bogdan", "Walek", "osu.cz");
        assertThat(out).contains("Portálu OU", "10.11.2026");
    }

    @Test
    void newsletterNamesInDifferentCases() {
        String text = """
            Za tým Centra marketingu, komunikace a popularizace

            Sabina Jesenovská

            Ostravská univerzita předala Ceny rektora a ocenila Zuzanu Čaputovou
            Mimořádné ocenění převzala Zuzana Čaputová. Oceněni byli také emeritní rektoři Jiří Močkoř, Vladimír Baar a Jan Lata.
            Srdečně vás zveme na Cestu za světlem – oslavy 17. listopadu v Ostravě, které pořádají studentské komory akademických senátů Ostravské univerzity a VŠB – Technické univerzity Ostrava.""";
        String out = anon(text);
        assertThat(out).doesNotContain("Sabina", "Jesenovská", "Zuzanu", "Čaputovou", "Zuzana", "Čaputová",
            "Jiří", "Močkoř", "Vladimír", "Baar", "Jan ", "Lata");
        // nazvy akci ("Ceny rektora", "Cestu za svetlem") se uprostred vety pro jistotu skryji - nevadi;
        // dulezite je, ze zustanou data a instituce
        assertThat(out).contains("Ostravská univerzita předala", "17. listopadu v Ostravě",
            "Ostravské univerzity", "VŠB – Technické univerzity Ostrava");
    }

    // ---------------------------------------------------------------- jmena mimo slovnik

    @Test
    void unknownNameMidSentence() {
        String out = anon("Úkol odevzdejte Kasianu Holubovi do pátku 21. 11. 2026.");
        assertThat(out).isEqualTo("Úkol odevzdejte ******* ******** do pátku 21. 11. 2026.");
    }

    @Test
    void foreignNameMidSentence() {
        assertThat(anon("Na cvičení vás zastoupí Nguyen Van An."))
            .isEqualTo("Na cvičení vás zastoupí ****** *** **.");
    }

    @Test
    void surnameOnlyMidSentence() {
        assertThat(anon("Konzultace u Holuba se ve středu ruší."))
            .isEqualTo("Konzultace u ****** se ve středu ruší.");
    }

    @Test
    void unknownNamesCountedAsPeople() {
        var result = anonymizer.anonymize("Zastoupí Kasian Holub a Nguyen Van An.", Set.of());
        assertThat(result.counts()).containsEntry(PiiType.MOZNE_JMENO, 2);
    }

    // ---------------------------------------------------------------- nazvy predmetu, lomitka, zkratky

    @Test
    void courseNameAfterCourseContextStays() {
        String[] texts = {
            "Přednáška z Dobývání znalostí odpadá.",
            "Změna rozvrhu: cvičení z Databázových systémů se přesouvá na pátek.",
            "Zkouška z předmětu Operační systémy bude 3. 12. 2026 v 9:00.",
            "Úkol č. 2 v kurzu ZS 2026/2027 Dobývání znalostí má termín 18. 11.",
            "Dnes odpadá hodina Softwarového inženýrství.",
        };
        for (String text : texts) {
            assertThat(anon(text)).isEqualTo(text);
        }
    }

    @Test
    void nameOutsideCourseContextIsStillHidden() {
        assertThat(anon("Přednáška z Dobývání znalostí odpadá, zastoupí Kasian Holub."))
            .isEqualTo("Přednáška z Dobývání znalostí odpadá, zastoupí ****** *****.");
    }

    @Test
    void wordsNextToSlashAreNotNames() {
        String text = "Materiály najdete v Classroom/Moodle, dotazy posílejte přes Discord/Teams.";
        assertThat(anon(text)).isEqualTo(text);
    }

    @Test
    void wordsWithTwoCapitalsInRowAreNotNames() {
        String text = "Přihlaste se do StudyIS, novinky najdete v NewsletterOU a výsledky v eDO a PowerBI.";
        assertThat(anon(text)).isEqualTo(text);
    }

    @Test
    void scheduleChangeSentencesStay() {
        String[] texts = {
            "Dnešní hodina odpadá.",
            "Odpadla hodina.",
            "Přesunula se hodina z úterý na středu 26. 11. od 14:00.",
            "Hodina se přesouvá do učebny E-305.",
            "Cvičení v pondělí 24. 11. odpadá, náhradní termín bude ve čtvrtek 27. 11. v 10:00.",
            "Výuka bude tento týden online přes Teams.",
            "Zítřejší přednáška z KIP/7DZDB je zrušena.",
        };
        for (String text : texts) {
            assertThat(anon(text)).isEqualTo(text);
        }
    }

    @Test
    void schoolInfoStaysVisible() {
        String text = """
            Termín: středa, 18. listopadu 2026, 23.55
            Korespondenční úkol č. 2 v kurzu ZS 2026/2027 - Dobývání znalostí (KIP/7DZDB) má být brzy dokončen.
            Zápočtový test z KIP/7DZDB proběhne v pondělí 24. 11. od 10:00 v učebně L-212, opravný termín je v LS.
            Přednáška ve čtvrtek odpadá, materiály najdete na Moodle a v Microsoft Teams.
            Setkání proběhne v Ostravě v atriu mezi budovami L a M.""";
        assertThat(anon(text)).isEqualTo(text);
    }

    @Test
    void recipientHeaderNamesAreHidden() {
        assertThat(anon("Komu Shakhova Olesia, + 13")).isEqualTo("Komu ******** ******, + 13");
    }

    @Test
    void declinedKnownName() {
        assertThat(anon("Napište panu Surému nebo Surého kolegům.", "Mgr. Ondřej Surý"))
            .isEqualTo("Napište panu ****** nebo ****** kolegům.");
    }

    @Test
    void ordinaryTextIsUntouched() {
        String text = """
            Úkol Korespondenční úkol č. 2 v kurzu ZS 2026/2027 - Dobývání znalostí (KIP/7DZDB) má být brzy dokončen.
            Přejít na aktivitu
            Čtěte to ve svém e-mailu? Stáhněte si mobilní aplikaci a přijímejte upozornění na svých mobilních zařízeních.
            Click the button to open Teams, see your activity, and explore the app.
            Současně na Moodle jsem aktualizoval celý obsah, jsou tam také všechny aktualizované přednášky.""";
        assertThat(anon(text)).isEqualTo(text);
    }

    @Test
    void countsPeopleNotWords() {
        var result = anonymizer.anonymize("Ing. Pavel Smolka, Ph.D. a Jan Lata, tel. 602 123 456", Set.of());
        assertThat(result.counts())
            .containsEntry(PiiType.OSOBA, 2)
            .containsEntry(PiiType.TITUL, 2)
            .containsEntry(PiiType.TELEFON, 1);
    }

    // ---------------------------------------------------------------- jmena z e-mailovych adres

    @Test
    void nameFromAddressOutsideDictionaryIsHiddenEvenAtSentenceStart() {
        // "Kasian" ani "Holub" nejsou ve slovniku; na zacatku vety by je pojistka nenasla
        var result = anonymizer.anonymize("Pište na kasian.holub@osu.cz.\nHolub přednášku zrušil.", Set.of());
        assertThat(result.text()).isEqualTo("Pište na " + "*".repeat("kasian.holub@osu.cz".length()) + ".\n***** přednášku zrušil.");
        assertThat(result.counts()).containsEntry(PiiType.OSOBA, 1);
    }

    @Test
    void addressWithoutDiacriticsFindsNameWithDiacritics() {
        assertThat(anon("Novák poslal výsledky, Nováka kontaktujte.", "jan.novak@osu.cz"))
            .isEqualTo("***** poslal výsledky, ****** kontaktujte.");
    }

    @Test
    void senderAddressFromHeaderHidesDeclinedName() {
        assertThat(anon("Holubovi pošlete úkol do pátku.", "kasian.holub2@osu.cz"))
            .isEqualTo("******** pošlete úkol do pátku.");
    }

    @Test
    void genericAddressesDoNotTeachNames() {
        String text = "Pište na studijni.oddeleni@osu.cz nebo no-reply@osu.cz.\nStudijní oddělení oznamuje změnu.\nReply není potřeba.";
        assertThat(anon(text, "info@osu.cz", "it.servis@osu.cz"))
            .isEqualTo("Pište na " + "*".repeat("studijni.oddeleni@osu.cz".length()) + " nebo ***************.\nStudijní oddělení oznamuje změnu.\nReply není potřeba.");
    }

    @Test
    void singlePartAddressDoesNotTeachName() {
        // holub@ muze byt cokoli (info@, podatelna@) - jedina cast se neuci
        assertThat(anon("Holub přednášku zrušil.", "holub@osu.cz")).isEqualTo("Holub přednášku zrušil.");
    }
}
