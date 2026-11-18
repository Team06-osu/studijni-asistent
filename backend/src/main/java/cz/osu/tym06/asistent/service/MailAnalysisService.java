package cz.osu.tym06.asistent.service;

import cz.osu.tym06.asistent.anonymization.Anonymizer;
import cz.osu.tym06.asistent.anonymization.NameDictionary;
import cz.osu.tym06.asistent.anonymization.PiiType;
import cz.osu.tym06.asistent.anonymization.RegexAnonymizer;
import cz.osu.tym06.asistent.model.AnonymizedEmailDto;
import cz.osu.tym06.asistent.model.EmailDto;
import cz.osu.tym06.asistent.model.MailMessage;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Orchestrator pipeline (v prototypu kroky 1 a 3: predzpracovani + anonymizace).
 * Kroky 4-7 (prompt, volani AI, validace, dozpracovani) se doplni pozdeji.
 */
@Service
public class MailAnalysisService {

    private static final Pattern TITLE = Pattern.compile(
        "(?<![\\p{L}.])(?:[Pp]rof|[Dd]oc|Mgr|MgA|Ing|Bc|BcA|MUDr|PhDr|RNDr|JUDr|Dr)\\.|Ph\\. ?D\\.|CSc\\.");

    private final GmailService gmail;
    private final Anonymizer anonymizer;
    private final NameDictionary firstNames;

    public MailAnalysisService(GmailService gmail, Anonymizer anonymizer, NameDictionary firstNames) {
        this.gmail = gmail;
        this.anonymizer = anonymizer;
        this.firstNames = firstNames;
    }

    public List<EmailDto> latest(String userKey, String accessToken) {
        return gmail.latest(userKey, accessToken).stream().map(EmailDto::of).toList();
    }

    /**
     * Anonymizovana verze: predmet + text. Jmena z hlavicek Od/Komu a jmeno prihlaseneho studenta
     * se pouziji jako napoveda - skryji se v textu i bez slovniku ("Diky, Sury").
     */
    public AnonymizedEmailDto anonymized(String userKey, String accessToken, String id, Set<String> userNames) {
        MailMessage m = gmail.one(userKey, accessToken, id);

        Set<String> known = new HashSet<>(userNames);
        known.addAll(personNames(m.from()));
        known.addAll(personNames(m.to()));
        known.addAll(addresses(m.from()));
        known.addAll(addresses(m.to()));

        Anonymizer.Result subject = anonymizer.anonymize(m.subject(), known);
        Anonymizer.Result body = anonymizer.anonymize(m.body(), known);

        Map<PiiType, Integer> counts = new EnumMap<>(PiiType.class);
        subject.counts().forEach((k, v) -> counts.merge(k, v, Integer::sum));
        body.counts().forEach((k, v) -> counts.merge(k, v, Integer::sum));
        return new AnonymizedEmailDto(m.id(), subject.text(), body.text(), counts);
    }

    /**
     * E-mailove adresy z hlavicky. Anonymizer se z nich nauci jmeno (kasian.holub@osu.cz -> Holub),
     * i kdyz adresa v textu zpravy neni.
     */
    static Set<String> addresses(String header) {
        Set<String> out = new HashSet<>();
        if (header != null) {
            Matcher m = RegexAnonymizer.EMAIL.matcher(header);
            while (m.find()) {
                out.add(m.group());
            }
        }
        return out;
    }

    /**
     * Zobrazovaci jmena z hlavicky ("Mgr. Ondrej Sury" &lt;x@osu.cz&gt;, Shakhova Olesia &lt;...&gt;).
     * Bere se jen jmeno s titulem nebo se znamym krestnim jmenem - "Microsoft Teams" nebo
     * "NewsletterOU" jmena osob nejsou.
     */
    Set<String> personNames(String header) {
        Set<String> names = new HashSet<>();
        if (header == null || header.isBlank()) {
            return names;
        }
        for (String part : header.split(">\\s*,")) {
            int lt = part.indexOf('<');
            String display = (lt >= 0 ? part.substring(0, lt) : "").replace("\"", "").strip();
            if (display.isEmpty() || display.contains("@")) {
                continue;
            }
            boolean hasTitle = TITLE.matcher(display).find();
            boolean hasFirstName = false;
            for (String w : display.split("[\\s,]+")) {
                hasFirstName |= firstNames.isFirstName(w);
            }
            if (hasTitle || hasFirstName) {
                names.add(display);
            }
        }
        return names;
    }
}
