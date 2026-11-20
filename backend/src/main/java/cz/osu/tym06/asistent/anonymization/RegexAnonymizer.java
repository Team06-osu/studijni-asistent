package cz.osu.tym06.asistent.anonymization;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Varianta A: anonymizace regexy + slovnikem jmen. Bezi cela v Jave, bez dalsi sluzby.
 *
 * <p>Postup:
 * <ol>
 *   <li>Regexy na pevne formaty: e-mail, telefon, rodne cislo, akademicke tituly.</li>
 *   <li>Jmena: slovnik krestnich jmen (vcetne padu) + sousedni slovo s velkym pismenem = prijmeni,
 *       jmeno po titulu, po pozdravu ("Zdravime Akim"), pred/po zaveru ("Diky, Sury"),
 *       zenska prijmeni na -ova/-ovou.</li>
 *   <li>Vsechna nalezena jmena (a jmena z hlavicek e-mailu) se pak skryji v celem textu,
 *       vcetne sklonovanych tvaru (Sury -> Suryho).</li>
 * </ol>
 * Nalezene udaje se nahradi hvezdickami se zachovanim mezer.
 */
@Component
@ConditionalOnProperty(name = "app.anonymizer", havingValue = "regex", matchIfMissing = true)
public class RegexAnonymizer implements Anonymizer {

    private static final int U = Pattern.UNICODE_CHARACTER_CLASS;

    /**
     * Odkaz ve spickatych zavorkach, jak ho vyrabi prevod HTML na text: {@code <https://...>}.
     * Muze byt zalomeny pres vic radku - bere se vse az po {@code >}.
     */
    static final Pattern BRACKETED_URL = Pattern.compile("(?<=<)\\s*(?:https?://|www\\.)[^<>]{1,3000}?(?=>)", U);

    /** Volny odkaz v textu; koncova interpunkce (tecka za vetou) do odkazu nepatri. */
    static final Pattern URL = Pattern.compile(
        "(?<![\\w@])(?:https?://|www\\.)[^\\s<>\"'\\[\\]{}|\\\\^`]+(?<![.,;:!?)])", U);

    /** jan.novak@osu.cz, Bogdan.Walek@osu.cz */
    public static final Pattern EMAIL = Pattern.compile("(?<![\\w.+-])[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+", U);

    /** 602 123 456, 602123456, +420 602 123 456, 00420-602-123-456 */
    static final Pattern PHONE = Pattern.compile(
        "(?<![\\w+])(?:(?:\\+|00) ?420[ \\u00A0-]?)?[1-9]\\d{2}(?:[ \\u00A0-]?\\d{3}){2}(?!\\w)", U);

    /** 990101/1234, 9901011234 nema lomitko -> nehledame (prilis mnoho falesnych nalezu) */
    static final Pattern BIRTH_NUMBER = Pattern.compile("(?<!\\d)\\d{2}[0-35-8]\\d[0-3]\\d ?/ ?\\d{3,4}(?!\\d)", U);

    /** Tituly pred jmenem: Mgr., Ing., prof., doc., RNDr., ... */
    static final Pattern TITLE_BEFORE = Pattern.compile(
        "(?<![\\p{L}.])(?:[Pp]rof|[Dd]oc|Mgr|MgA|Ing|Bc|BcA|MUDr|MDDr|MVDr|PhDr|RNDr|JUDr|PaedDr|PharmDr|ThDr|ThLic|ICDr|RSDr|Dr)\\.", U);

    /** Tituly za jmenem: Ph.D., CSc., DiS., MBA, ... */
    static final Pattern TITLE_AFTER = Pattern.compile(
        "(?<!\\p{L})(?:Ph\\. ?D\\.|CSc\\.|DrSc\\.|DSc\\.|DiS\\.|MBA(?!\\p{L})|LL\\. ?M\\.|MSc\\.|BSc\\.|Th\\. ?D\\.|Art\\. ?D\\.|dr\\. ?h\\. ?c\\.)", U);

    /** Pozdrav na zacatku: "Zdravime Akim," -> nasleduje jmeno */
    static final Pattern GREETING = Pattern.compile(
        "(?<!\\p{L})(?:[Zz]dravím|[Zz]dravíme|[Aa]hoj|[Čč]au|[Dd]obrý den|[Dd]obré ráno|[Dd]obrý večer|[Vv]ážen[ýá](?: pane| paní)?|[Mm]il[ýá]|Hello|Hi|Dear"
            + "|[Pp]an|[Pp]ane|[Pp]anu|[Pp]ana|[Pp]anem|[Pp]aní)\\s*,?\\s+", U);

    /** Zaver: "Diky, Sury" / "S pozdravem\nPavel Smolka" -> nasleduje podpis */
    static final Pattern CLOSING = Pattern.compile(
        "(?<!\\p{L})(?:Díky|Děkuji|Děkujeme|S pozdravem|Se srdečným pozdravem|S přátelským pozdravem|Zdraví|S úctou"
            + "|Hezký den|Pěkný den|Best regards|Kind regards|Regards|Thanks|Cheers)\\s*[,!.]?\\s+", U);

    /**
     * Kontext predmetu: velke slovo hned za "prednaska z", "cviceni z", "v kurzu", "zkouska z predmetu"...
     * je nazev predmetu, ne jmeno ("Prednaska z Dobyvani znalosti odpada").
     */
    static final Pattern COURSE_CONTEXT = Pattern.compile(
        "(?<!\\p{L})(?:přednášk\\p{L}*|cvičení\\p{L}*|předmět\\p{L}*|kurz\\p{L}*|seminář\\p{L}*|zkoušk\\p{L}*"
            + "|zkouš\\p{L}*|zápočt\\p{L}*|test\\p{L}*|úkol\\p{L}*|výuk\\p{L}*|hodin\\p{L}*|projekt\\p{L}*"
            + "|materiál\\p{L}*|látk\\p{L}*)"
            + "(?:\\s+(?:z|ze|v|ve|do|na|k|ke|pro|o|předmětu|kurzu))*"
            + "(?:\\s+(?:ZS|LS)\\s+\\d{4}/\\d{4})?"          // "v kurzu ZS 2026/2027 Dobyvani znalosti"
            + "(?:\\s+[-–:])?\\s+",                            // "v kurzu ZS 2026/2027 - Dobyvani znalosti"
        U | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Dve velka pismena za sebou (IETF, StudyIS, NewsletterOU) = zkratka/nazev, ne jmeno. */
    private static final Pattern TWO_UPPER = Pattern.compile("\\p{Lu}{2}", U);

    static final Pattern WORD = Pattern.compile("\\p{L}+(?:[-'’]\\p{L}+)*", U);
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern SPACES_OR_COMMA = Pattern.compile("[ \\t\\u00A0]*,?[ \\t\\u00A0]*");

    /**
     * Slova s velkym pismenem, ktera nejsou jmena (pozdravy, zajmena, instituce, dny...).
     * Porovnava se malymi pismeny.
     */
    static final Set<String> NOT_NAMES = Set.of(
        "dobrý", "dobré", "vážený", "vážená", "vážené", "vážení", "milý", "milá", "milé", "milí", "ahoj", "zdravím",
        "zdravíme", "děkuji", "děkujeme", "díky", "pozdravem", "pan", "pane", "pana", "panu", "panem", "paní",
        "vy", "vám", "vás", "vámi", "váš", "vaše", "vaši", "vašeho", "ty", "ti", "tobě", "tebe", "tvůj", "my", "nám",
        "všem", "všichni", "moc", "prosím", "student", "studenti", "studentka", "studentky", "kolegové", "kolegyně",
        "pondělí", "úterý", "středa", "středu", "čtvrtek", "pátek", "sobota", "neděle",
        "univerzita", "univerzity", "fakulta", "fakulty", "katedra", "katedry", "ústav", "portál", "portálu",
        "moodle", "teams", "microsoft", "google", "gmail", "outlook", "stag", "newsletter",
        "nová", "nové", "novou", "hotová", "hotové", "celková", "celkové", "termínová", "úkolová",
        "the", "you", "your", "and", "open", "click", "chat", "team", "hello", "dear", "thanks", "regards");

    /** Casti e-mailovych adres, ktere nejsou jmena (studijni.oddeleni@, no-reply@, it.servis@). */
    static final Set<String> GENERIC_MAIL_WORDS = Set.of(
        "no", "not", "reply", "noreply", "donotreply", "do", "info", "admin", "administrator", "support", "help",
        "helpdesk", "desk", "office", "kontakt", "contact", "mail", "email", "mailer", "daemon", "postmaster",
        "bounce", "bounces", "notification", "notifications", "notify", "alert", "alerts", "news", "newsletter",
        "marketing", "sales", "hr", "it", "web", "webmaster", "servis", "service", "services", "podpora", "team",
        "tym", "sekretariat", "studijni", "oddeleni", "studium", "student", "studenti", "stud", "spravce", "system",
        "calendar", "account", "accounts", "billing", "security", "feedback", "hello", "ahoj", "dekanat", "rektorat",
        "podatelna", "knihovna", "library", "jobs", "kariera", "career", "osu", "fei", "prf", "ff", "fu", "lf", "fsr");

    private final NameDictionary firstNames;
    private final AllowedWords allowedWords;

    public RegexAnonymizer(NameDictionary firstNames, AllowedWords allowedWords) {
        this.firstNames = firstNames;
        this.allowedWords = allowedWords;
    }

    @Override
    public Result anonymize(String text, Set<String> knownNames, PseudonymMap pseudonyms) {
        if (text == null || text.isBlank()) {
            String empty = text == null ? "" : text;
            return new Result(empty, empty, Map.of());
        }
        var ctx = new Ctx(text);
        if (knownNames != null) {
            for (String known : knownNames) {
                // znama jmena ("Mgr. Ondrej Sury") i adresy z hlavicek Od/Komu (kasian.holub@osu.cz)
                Matcher email = EMAIL.matcher(known);
                if (email.matches()) {
                    learnFromEmail(ctx, known.substring(0, known.indexOf('@')));
                } else {
                    ctx.learnPhrase(known);
                }
            }
        }

        // 1) Pevne formaty (odkaz cely jako jeden usek - slova uvnitr URL nejsou jmena)
        findUrls(ctx);
        findEmails(ctx);
        addAll(ctx, PHONE, PiiType.TELEFON);
        addAll(ctx, BIRTH_NUMBER, PiiType.RODNE_CISLO);
        addAll(ctx, TITLE_BEFORE, PiiType.TITUL);
        addAll(ctx, TITLE_AFTER, PiiType.TITUL);

        // 2) Slova mimo e-maily a tituly; jmena kolem titulu
        List<Token> tokens = tokenize(ctx);
        findNamesAroundTitles(ctx, tokens);

        // 3) Jmena podle slovniku a kontextu
        findDictionaryNames(ctx, tokens);
        findFemaleSurnames(ctx, tokens);
        findAfterPattern(ctx, tokens, GREETING, 2, false);
        findAfterPattern(ctx, tokens, CLOSING, 3, true);

        // 4) Vsechna zname jmena v celem textu (i sklonovana)
        findKnownNames(ctx, tokens);

        // 5) Pojistka: kazde dalsi slovo s velkym pismenem uprostred vety, ktere neni povolene
        //    (jmena mimo slovnik: "odevzdejte Kasianu Holubovi", "u Holuba", "Nguyen Van An")
        findUnknownCapitalized(ctx, tokens);

        return ctx.mask(pseudonyms);
    }

    // ------------------------------------------------------------------ detektory

    /** Odkazy: nejdriv {@code <...>} (i zalomene), pak volne URL, ktere nelezi uvnitr predchozich. */
    private void findUrls(Ctx ctx) {
        List<int[]> bracketed = new ArrayList<>();
        Matcher b = BRACKETED_URL.matcher(ctx.text);
        while (b.find()) {
            int start = b.start();
            while (start < b.end() && Character.isWhitespace(ctx.text.charAt(start))) {
                start++;
            }
            ctx.add(start, b.end(), PiiType.ODKAZ);
            bracketed.add(new int[] {start, b.end()});
        }
        Matcher m = URL.matcher(ctx.text);
        while (m.find()) {
            int s = m.start();
            if (bracketed.stream().noneMatch(r -> r[0] <= s && s < r[1])) {
                ctx.add(s, m.end(), PiiType.ODKAZ);
            }
        }
    }

    private void findEmails(Ctx ctx) {
        Matcher m = EMAIL.matcher(ctx.text);
        while (m.find()) {
            ctx.add(m.start(), m.end(), PiiType.EMAIL);
            learnFromEmail(ctx, m.group().substring(0, m.group().indexOf('@')));
        }
    }

    /**
     * Z lokalni casti adresy se nauci jmena, ktera se pak skryji v celem textu (krok 5):
     * <ul>
     *   <li>obsahuje-li krestni jmeno ze slovniku, nauci se vsechny casti: bogdan.walek -> Bogdan, Walek;</li>
     *   <li>jinak, ma-li adresa tvar jmeno.prijmeni (2-3 casti) a zadna cast neni obecne slovo
     *       (info, studijni, noreply...), nauci se casti s alespon 3 pismeny:
     *       kasian.holub -> Kasian, Holub; nguyen.van.an -> Nguyen, Van.</li>
     * </ul>
     * Jedina cast (novak@, info@) se neuci - nejde poznat, jestli je to jmeno.
     */
    private void learnFromEmail(Ctx ctx, String local) {
        List<String> parts = new ArrayList<>();
        for (String p : local.split("[._+-]+")) {
            String letters = p.replaceAll("\\d+", "");       // jan.novak2 -> novak
            if (!letters.isEmpty()) {
                parts.add(letters);
            }
        }
        if (parts.isEmpty() || !parts.stream().allMatch(p -> p.chars().allMatch(Character::isLetter))) {
            return;
        }
        if (parts.stream().anyMatch(firstNames::isFirstName)) {
            parts.stream().filter(p -> p.length() >= 2).forEach(ctx::learn);
            return;
        }
        boolean personLike = parts.size() >= 2 && parts.size() <= 3
            && parts.stream().noneMatch(p -> GENERIC_MAIL_WORDS.contains(p.toLowerCase(Locale.ROOT))
                || allowedWords.isAllowed(p) || NOT_NAMES.contains(p.toLowerCase(Locale.ROOT)));
        if (personLike) {
            parts.stream().filter(p -> p.length() >= 3).forEach(ctx::learn);
        }
    }

    private void addAll(Ctx ctx, Pattern pattern, PiiType type) {
        Matcher m = pattern.matcher(ctx.text);
        while (m.find()) {
            ctx.add(m.start(), m.end(), type);
        }
    }

    private void findNamesAroundTitles(Ctx ctx, List<Token> tokens) {
        // jmeno za titulem pred jmenem: "Mgr. Ondrej Sury", "prof. Ing. Jan Novak"
        Matcher before = TITLE_BEFORE.matcher(ctx.text);
        while (before.find()) {
            int i = firstTokenAfter(tokens, before.end());
            if (i >= 0 && SPACES.matcher(ctx.text.substring(before.end(), tokens.get(i).start)).matches()) {
                markRun(ctx, tokens, i, 3, +1);
            }
        }
        // jmeno pred titulem za jmenem: "Pavel Smolka, Ph.D."
        Matcher after = TITLE_AFTER.matcher(ctx.text);
        while (after.find()) {
            int i = lastTokenBefore(tokens, after.start());
            if (i >= 0 && SPACES_OR_COMMA.matcher(ctx.text.substring(tokens.get(i).end, after.start())).matches()) {
                markRun(ctx, tokens, i, 3, -1);
            }
        }
    }

    private void findDictionaryNames(Ctx ctx, List<Token> tokens) {
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (!isCapitalized(t.text) || t.slash || !firstNames.isFirstName(t.text) || ctx.coveredByRegex(t)) {
                continue;
            }
            ctx.addName(t);
            // prijmeni za jmenem: "Pavel Smolka", "Zuzanu Caputovou"
            for (int j = i + 1; j <= i + 2 && j < tokens.size() && adjacent(ctx, tokens, j - 1, j)
                && isNameCandidate(tokens.get(j)) && !ctx.coveredByRegex(tokens.get(j)); j++) {
                ctx.addName(tokens.get(j));
            }
            // prijmeni pred jmenem: "Vajgl Marek", "Shakhova Olesia"
            if (i > 0 && adjacent(ctx, tokens, i - 1, i) && isNameCandidate(tokens.get(i - 1))
                && !ctx.coveredByRegex(tokens.get(i - 1))) {
                ctx.addName(tokens.get(i - 1));
            }
        }
    }

    /** Zenska prijmeni: Novakova, Novakovou (ne na zacatku vety - "Nova budova..."). */
    private void findFemaleSurnames(Ctx ctx, List<Token> tokens) {
        for (Token t : tokens) {
            String lower = t.text.toLowerCase(Locale.ROOT);
            if (t.text.length() >= 5 && isNameCandidate(t) && !ctx.coveredByRegex(t)
                && (lower.endsWith("ová") || lower.endsWith("ovou") || lower.endsWith("ové"))
                && !isSentenceStart(ctx.text, t.start)) {
                ctx.addName(t);
            }
        }
    }

    /**
     * Jmeno za pozdravem ("Zdravime Akim,") nebo podpis za zaverem ("Diky, Sury").
     * U zaveru musi po jmenu nasledovat konec radku/textu nebo interpunkce.
     */
    private void findAfterPattern(Ctx ctx, List<Token> tokens, Pattern pattern, int maxWords, boolean requireLineEnd) {
        Matcher m = pattern.matcher(ctx.text);
        while (m.find()) {
            int i = firstTokenAfter(tokens, m.end());
            if (i < 0 || tokens.get(i).start != m.end() || !isNameCandidate(tokens.get(i))) {
                continue;
            }
            int last = i;
            while (last + 1 < tokens.size() && last + 1 < i + maxWords && adjacent(ctx, tokens, last, last + 1)
                && isNameCandidate(tokens.get(last + 1))) {
                last++;
            }
            if (requireLineEnd && !endsLine(ctx.text, tokens.get(last).end)) {
                continue;
            }
            for (int k = i; k <= last; k++) {
                ctx.addName(tokens.get(k));
            }
        }
    }

    /** Vsechna nauceni jmena v celem textu, vcetne sklonovani: Sury -> Suryho, Walek -> Walkovi. */
    private void findKnownNames(Ctx ctx, List<Token> tokens) {
        // porovnava se bez diakritiky: z adresy jan.novak@ se najde i "Novák", "Nováka"
        Set<String> stems = new HashSet<>();
        for (String name : ctx.learned) {
            stems.add(stem(stripDiacritics(name)));
        }
        for (Token t : tokens) {
            if (!isCapitalized(t.text) || t.slash || ctx.coveredByRegex(t)) {
                continue;
            }
            String lower = stripDiacritics(t.text.toLowerCase(Locale.ROOT));
            for (String s : stems) {
                if (lower.startsWith(s) && lower.length() <= s.length() + 4) {
                    ctx.add(t.start, t.end, PiiType.OSOBA);
                    break;
                }
            }
        }
    }

    /**
     * V cestine se velkym pismenem uprostred vety pise skoro jen vlastni jmeno. Proto se skryje kazde
     * takove slovo, ktere neni na seznamu povolenych (allowed-words.txt) ani v NOT_NAMES.
     * Zustanou: slova na zacatku vety / radku / za pomlckou, dvojteckou nebo uvozovkami,
     * zkratky velkymi pismeny (KIP, ZS, IETF), cisla, data a dny v tydnu (pisou se malym pismenem).
     */
    private void findUnknownCapitalized(Ctx ctx, List<Token> tokens) {
        Set<Integer> courseNames = courseNameTokens(ctx, tokens);
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (isNameCandidate(t) && !ctx.covered(t) && !allowedWords.isAllowed(t.text)
                && !isSentenceStart(ctx.text, t.start) && !courseNames.contains(i)) {
                ctx.add(t.start, t.end, PiiType.MOZNE_JMENO);
            }
        }
    }

    /** Indexy slov, ktera jsou nazvem predmetu: prvni velke slovo za COURSE_CONTEXT + navazujici velka slova. */
    private static Set<Integer> courseNameTokens(Ctx ctx, List<Token> tokens) {
        Set<Integer> result = new HashSet<>();
        Matcher m = COURSE_CONTEXT.matcher(ctx.text);
        while (m.find()) {
            int i = firstTokenAfter(tokens, m.end());
            if (i < 0 || tokens.get(i).start != m.end() || !isCapitalized(tokens.get(i).text)) {
                continue;
            }
            result.add(i);
            for (int j = i + 1; j < tokens.size() && j <= i + 2 && adjacent(ctx, tokens, j - 1, j)
                && isCapitalized(tokens.get(j).text); j++) {
                result.add(j);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ pomocne

    private void markRun(Ctx ctx, List<Token> tokens, int from, int maxWords, int direction) {
        int count = 0;
        for (int i = from; i >= 0 && i < tokens.size() && count < maxWords; i += direction) {
            Token t = tokens.get(i);
            if (!isNameCandidate(t) || ctx.coveredByRegex(t)) {
                break;
            }
            if (count > 0 && !adjacent(ctx, tokens, Math.min(i, i - direction), Math.max(i, i - direction))) {
                break;
            }
            ctx.addName(t);
            count++;
        }
    }

    /** Slova textu; slova uvnitr e-mailu, telefonu nebo titulu se vynechaji. */
    private static List<Token> tokenize(Ctx ctx) {
        List<Token> tokens = new ArrayList<>();
        Matcher m = WORD.matcher(ctx.text);
        while (m.find()) {
            // slovo u lomitka (IS/STAG, Moodle/Teams) neni jmeno
            boolean slash = (m.start() > 0 && ctx.text.charAt(m.start() - 1) == '/')
                || (m.end() < ctx.text.length() && ctx.text.charAt(m.end()) == '/');
            Token t = new Token(m.start(), m.end(), m.group(), slash);
            if (!ctx.coveredByRegex(t)) {
                tokens.add(t);
            }
        }
        return tokens;
    }

    private static int firstTokenAfter(List<Token> tokens, int pos) {
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).start >= pos) {
                return i;
            }
        }
        return -1;
    }

    private static int lastTokenBefore(List<Token> tokens, int pos) {
        for (int i = tokens.size() - 1; i >= 0; i--) {
            if (tokens.get(i).end <= pos) {
                return i;
            }
        }
        return -1;
    }

    /** Dve slova vedle sebe na stejnem radku, mezi nimi jen mezery. */
    private static boolean adjacent(Ctx ctx, List<Token> tokens, int a, int b) {
        return SPACES.matcher(ctx.text.substring(tokens.get(a).end, tokens.get(b).start)).matches();
    }

    static boolean isCapitalized(String w) {
        return w.length() >= 2
            && Character.isUpperCase(w.codePointAt(0))
            && !TWO_UPPER.matcher(w).find();     // KIP, IETF, StudyIS, NewsletterOU nejsou jmena
    }

    static boolean isNameCandidate(Token t) {
        return isCapitalized(t.text) && !t.slash && !NOT_NAMES.contains(t.text.toLowerCase(Locale.ROOT));
    }

    private static boolean isSentenceStart(String text, int pos) {
        int i = pos - 1;
        while (i >= 0 && text.charAt(i) == ' ') {
            i--;
        }
        // konec vety, zacatek radku, uvozovky, zavorka, odrazka, pomlcka ("ZS 2026/2027 - Dobyvani znalosti")
        return i < 0 || ".!?:;\"“„”«»'‚‘([\n\r•*-–—/>".indexOf(text.charAt(i)) >= 0;
    }

    private static boolean endsLine(String text, int pos) {
        int i = pos;
        while (i < text.length() && (text.charAt(i) == ' ' || ",.!".indexOf(text.charAt(i)) >= 0)) {
            i++;
        }
        return i >= text.length() || text.charAt(i) == '\n' || text.charAt(i) == '\r';
    }

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    static String stripDiacritics(String s) {
        return MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
    }

    /** Kmen jmena pro hledani sklonovanych tvaru: Sury -> sur, Walek -> walek, Smolka -> smolk. */
    static String stem(String name) {
        String s = name.toLowerCase(Locale.ROOT);
        String stripped = s.replaceAll("[aeiouyáéíóúůýě]+$", "");
        return stripped.length() >= 3 ? stripped : s;
    }

    /** @param slash slovo stoji primo u lomitka (IS/STAG) - neni to jmeno */
    record Token(int start, int end, String text, boolean slash) {
    }

    record Span(int start, int end, PiiType type) {
    }

    /** Stav jednoho behu anonymizace. */
    private static final class Ctx {
        final String text;
        final List<Span> spans = new ArrayList<>();
        final Set<String> learned = new HashSet<>();

        Ctx(String text) {
            this.text = text;
        }

        void add(int start, int end, PiiType type) {
            spans.add(new Span(start, end, type));
        }

        void addName(Token t) {
            add(t.start, t.end, PiiType.OSOBA);
            learn(t.text);
        }

        void learn(String word) {
            if (word.length() >= 2 && !NOT_NAMES.contains(word.toLowerCase(Locale.ROOT))) {
                learned.add(word.toLowerCase(Locale.ROOT));
            }
        }

        /** "Mgr. Ondrej Sury" -> naucit se Ondrej, Sury (tituly a kratka slova se preskoci). */
        void learnPhrase(String phrase) {
            Matcher m = WORD.matcher(phrase);
            while (m.find()) {
                String w = m.group();
                if (isCapitalized(w) && !TITLE_BEFORE.matcher(w + ".").matches()
                    && !TITLE_AFTER.matcher(w + ".").matches() && !"Ph".equals(w)) {
                    learn(w);
                }
            }
        }

        /** Slovo uz je skryte (jakymkoli pravidlem). */
        boolean covered(Token t) {
            for (Span s : spans) {
                if (s.start < t.end && t.start < s.end) {
                    return true;
                }
            }
            return false;
        }

        /** Slovo uz je soucasti e-mailu, telefonu nebo titulu. */
        boolean coveredByRegex(Token t) {
            for (Span s : spans) {
                if (s.type != PiiType.OSOBA && s.type != PiiType.MOZNE_JMENO && s.start < t.end && t.start < s.end) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Prepise nalezene useky: do {@code text} hvezdickami (pro dashboard), do {@code pseudonymized}
         * znackami z {@code pseudonyms} (pro AI). Jmeno + prijmeni vedle sebe = jedna znacka [OSOBA_1].
         */
        Result mask(PseudonymMap pseudonyms) {
            // prednost maji regexy (EMAIL, TELEFON...) pred OSOBA - poradi enumu
            spans.sort(Comparator.comparingInt(Span::start).thenComparing(Span::type));
            char[] out = text.toCharArray();
            boolean[] masked = new boolean[out.length];
            Map<PiiType, Integer> counts = new EnumMap<>(PiiType.class);
            List<Span> accepted = new ArrayList<>();

            Span prev = null;
            for (Span s : spans) {
                boolean overlaps = false;
                for (int i = s.start; i < s.end; i++) {
                    overlaps |= masked[i];
                }
                if (overlaps) {
                    continue;
                }
                for (int i = s.start; i < s.end; i++) {
                    masked[i] = true;
                    if (!Character.isWhitespace(out[i])) {
                        out[i] = '*';
                    }
                }
                accepted.add(s);
                // "Ondrej Sury" / "Kasianu Holubovi" = jedna osoba, ne dve
                boolean nameLike = isNameLike(s);
                boolean samePerson = nameLike && prev != null && prev.type == s.type
                    && SPACES.matcher(text.substring(prev.end, s.start)).matches();
                if (!samePerson) {
                    counts.merge(s.type, 1, Integer::sum);
                }
                prev = s;
            }
            return new Result(new String(out), pseudonymize(accepted, pseudonyms), counts);
        }

        /** Text pro AI: kazdy usek (nebo skupina slov jednoho jmena) -> znacka [TYP_n]. */
        private String pseudonymize(List<Span> accepted, PseudonymMap pseudonyms) {
            StringBuilder sb = new StringBuilder(text.length());
            int pos = 0;
            int i = 0;
            while (i < accepted.size()) {
                Span first = accepted.get(i);
                int end = first.end;
                PiiType type = first.type;
                int j = i + 1;
                // sousedni slova jmena ("Pavel Smolka", "Nguyen Van An") = jedna osoba
                while (isNameLike(first) && j < accepted.size() && isNameLike(accepted.get(j))
                    && SPACES.matcher(text.substring(end, accepted.get(j).start)).matches()) {
                    if (accepted.get(j).type == PiiType.OSOBA) {
                        type = PiiType.OSOBA;
                    }
                    end = accepted.get(j).end;
                    j++;
                }
                sb.append(text, pos, first.start);
                sb.append(pseudonyms.tokenFor(type, text.substring(first.start, end)));
                pos = end;
                i = j;
            }
            sb.append(text, pos, text.length());
            return sb.toString();
        }

        private static boolean isNameLike(Span s) {
            return s.type == PiiType.OSOBA || s.type == PiiType.MOZNE_JMENO;
        }
    }
}
