package cz.osu.tym06.asistent.ai;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.json.JsonMapper;

/**
 * "AI" bez AI: jednoducha klicova slova. Slouzi jen k vyvoji a demu bez API klice -
 * cela pipeline (anonymizace -> volani -> validace -> doplneni jmen) bezi stejne jako s modelem.
 * Jistota je schvalne nizka (0,5), takze dozpracovani oznaci zpravu jako dulezitou.
 */
public class MockAiClient implements AiClient {

    private static final Pattern EMAIL_BLOCK = Pattern.compile("<email>\\s*(.*?)\\s*</email>", Pattern.DOTALL);
    private static final Pattern PERSON = Pattern.compile("\\[OSOBA_\\d+]");
    private static final Pattern LINK = Pattern.compile("\\[ODKAZ_\\d+]");
    private static final Pattern DATE_TIME = Pattern.compile(
        "(?:(?:pondělí|úterý|středa|středu|čtvrtek|pátek|sobota|sobotu|neděle|neděli|zítra|dnes)\\s*)?"
            + "\\d{1,2}\\.\\s?\\d{1,2}\\.(?:\\s?\\d{4})?(?:\\s*(?:v|od|do)?\\s*\\d{1,2}[:.]\\d{2})?"
            + "|(?:zítra|dnes)(?:\\s*(?:v|od)\\s*\\d{1,2}[:.]\\d{2})?",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ROOM = Pattern.compile(
        "(?:místnost\\w*|učebn\\w*|v posluchárně|room)\\s+([A-Z]{0,3}\\s?\\d{1,4}[A-Za-z]?)", Pattern.CASE_INSENSITIVE);

    private static final Map<MailCategory, Pattern> RULES = new LinkedHashMap<>();

    static {
        int f = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        RULES.put(MailCategory.ZRUSENI_VYUKY, Pattern.compile("odpadá|odpadne|zrušen|nekoná|ruším", f));
        RULES.put(MailCategory.PRESUN_VYUKY, Pattern.compile("přesun|přesouvá|přeložen|náhradní|změna (?:místnosti|termínu|času)|místo v", f));
        RULES.put(MailCategory.ZPOZDENI, Pattern.compile("zpozd|zpožd|opozd|přijdu později|začneme později|zdržím", f));
        RULES.put(MailCategory.OMLUVA, Pattern.compile("omlouv|omluv|nemoc|nebudu moci přijít|nepřítom", f));
        RULES.put(MailCategory.ZKOUSKA, Pattern.compile("zkouš|zápočt|test|písemk", f));
        RULES.put(MailCategory.UKOL_TERMIN, Pattern.compile("odevzd|úkol|deadline|projekt|semestráln", f));
        RULES.put(MailCategory.ADMINISTRATIVA, Pattern.compile("STAG|studijní oddělení|zápis|poplat|stipend|potvrzení", f));
        RULES.put(MailCategory.INFORMACE, Pattern.compile("newsletter|pozvánk|akce|oznám|informuj", f));
    }

    private final JsonMapper json;

    public MockAiClient(JsonMapper json) {
        this.json = json;
    }

    @Override
    public String complete(String systemPrompt, String userMessage) {
        Matcher block = EMAIL_BLOCK.matcher(userMessage);
        String email = block.find() ? block.group(1) : userMessage;

        MailCategory category = MailCategory.OSTATNI;
        for (var rule : RULES.entrySet()) {
            if (rule.getValue().matcher(email).find()) {
                category = rule.getKey();
                break;
            }
        }
        Importance importance = switch (category) {
            case ZRUSENI_VYUKY, PRESUN_VYUKY, ZPOZDENI, ZKOUSKA, UKOL_TERMIN -> Importance.VYSOKA;
            case INFORMACE -> Importance.NIZKA;
            default -> Importance.STREDNI;
        };

        Matcher person = PERSON.matcher(email);
        Matcher dates = DATE_TIME.matcher(email);
        String first = dates.find() ? dates.group().strip() : null;
        String second = dates.find() ? dates.group().strip() : null;
        Matcher room = ROOM.matcher(email);

        String subject = email.lines().filter(l -> l.startsWith("Předmět:")).findFirst()
            .map(l -> l.substring("Předmět:".length()).strip()).orElse("");

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("predmet", null);
        details.put("puvodni_termin", category == MailCategory.PRESUN_VYUKY ? first : category == MailCategory.UKOL_TERMIN ? null : first);
        details.put("novy_termin", category == MailCategory.PRESUN_VYUKY ? second : null);
        details.put("misto", room.find() ? room.group(1) : null);
        details.put("osoba", person.find() ? person.group() : null);
        details.put("ukol_pro_studenta", null);
        details.put("termin_splneni", category == MailCategory.UKOL_TERMIN ? first : null);
        Matcher link = LINK.matcher(email);
        details.put("odkaz", link.find() ? link.group() : null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kategorie", category.name());
        out.put("dulezitost", importance.name());
        out.put("jistota", 0.5);
        out.put("shrnuti", "[mock] " + category.label() + (subject.isEmpty() ? "" : ": " + subject)
            + (details.get("osoba") != null ? " (od " + details.get("osoba") + ")" : "") + ".");
        out.put("podrobnosti", details);
        return json.writeValueAsString(out);
    }

    @Override
    public String description() {
        return "mock (bez AI, jen klíčová slova)";
    }
}
