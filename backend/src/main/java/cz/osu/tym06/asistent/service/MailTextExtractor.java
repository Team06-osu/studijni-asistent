package cz.osu.tym06.asistent.service;

import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Safelist;

/**
 * Krok 1 pipeline - predzpracovani: MIME + base64url -> cisty text.
 * Prilohy se preskakuji, HTML se prevadi Jsoupem, citace predchozich zprav se odstrani.
 */
public final class MailTextExtractor {

    private static final Pattern CHARSET = Pattern.compile("charset=\"?([\\w.:-]+)\"?", Pattern.CASE_INSENSITIVE);
    /** "Dne 1. 11. 2026 v 10:00 Jan Novak napsal(a):" / "On ... wrote:" - odtud dal je citace */
    private static final Pattern QUOTE_HEADER = Pattern.compile(
        "(?m)^(?:Dne .{5,120} napsal(?:\\(a\\))?:|On .{5,160} wrote:|-----Original Message-----|-----Původní zpráva-----).*$");

    private MailTextExtractor() {
    }

    /** Vrati cisty text tela zpravy; preferuje text/plain, jinak text/html. */
    public static String extract(MessagePart payload) {
        String plain = findPart(payload, "text/plain");
        if (plain != null && !plain.isBlank()) {
            return clean(plain);
        }
        String html = findPart(payload, "text/html");
        return html == null ? "" : clean(htmlToText(html));
    }

    private static String findPart(MessagePart part, String mimeType) {
        if (part == null) {
            return null;
        }
        boolean attachment = part.getFilename() != null && !part.getFilename().isEmpty();
        if (!attachment && mimeType.equalsIgnoreCase(part.getMimeType())
            && part.getBody() != null && part.getBody().getData() != null) {
            return new String(part.getBody().decodeData(), charsetOf(part.getHeaders()));
        }
        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                String found = findPart(child, mimeType);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Charset charsetOf(List<MessagePartHeader> headers) {
        if (headers != null) {
            for (MessagePartHeader h : headers) {
                if ("Content-Type".equalsIgnoreCase(h.getName())) {
                    Matcher m = CHARSET.matcher(h.getValue());
                    if (m.find()) {
                        try {
                            return Charset.forName(m.group(1));
                        } catch (Exception ignored) {
                            // neznama znakova sada -> UTF-8
                        }
                    }
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    /** HTML -> text se zachovanim odstavcu a radku. */
    static String htmlToText(String html) {
        Document doc = Jsoup.parse(html);
        doc.select("script, style, head, title").remove();
        doc.outputSettings(new Document.OutputSettings().prettyPrint(false));
        doc.select("br").after("\\n");
        doc.select("p, div, tr, li, h1, h2, h3, h4, h5, h6, table, blockquote").before("\\n");
        String withBreaks = doc.body().html().replace("\\n", "\n");
        String text = Jsoup.clean(withBreaks, "", Safelist.none(), new Document.OutputSettings().prettyPrint(false));
        return Parser.unescapeEntities(text, false);
    }

    /** Odstraneni citaci, normalizace mezer a prazdnych radku. */
    static String clean(String text) {
        String t = text.replace("\r\n", "\n").replace('\r', '\n').replace(' ', ' ');
        Matcher quote = QUOTE_HEADER.matcher(t);
        if (quote.find()) {
            t = t.substring(0, quote.start());
        }
        StringBuilder sb = new StringBuilder();
        for (String line : t.split("\n", -1)) {
            String l = line.strip().replaceAll("[ \\t]+", " ");
            if (l.startsWith(">")) {
                continue;                       // citovany radek
            }
            sb.append(l).append('\n');
        }
        return sb.toString().replaceAll("\n{3,}", "\n\n").strip();
    }

    /** Hodnota hlavicky (Subject, From, To...). */
    public static String header(MessagePart payload, String name) {
        if (payload == null || payload.getHeaders() == null) {
            return "";
        }
        return payload.getHeaders().stream()
            .filter(h -> name.toLowerCase(Locale.ROOT).equals(h.getName().toLowerCase(Locale.ROOT)))
            .map(MessagePartHeader::getValue)
            .findFirst()
            .orElse("");
    }
}
