package cz.osu.tym06.asistent.service;

import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.Message;
import cz.osu.tym06.asistent.model.MailMessage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gmail klient - jen cteni (scope gmail.readonly, pouze GET).
 * users.messages.list (in:inbox) + users.messages.get (format=full) pro kazdou zpravu.
 */
@Service
public class GmailService {

    private static final HttpTransport TRANSPORT = new NetHttpTransport();

    private final Cache cache;
    private final int maxResults;
    private final int maxBodyChars;

    public GmailService(CacheManager cacheManager,
                        @Value("${app.gmail.max-results}") int maxResults,
                        @Value("${app.gmail.max-body-chars}") int maxBodyChars) {
        this.cache = cacheManager.getCache("messages");
        this.maxResults = maxResults;
        this.maxBodyChars = maxBodyChars;
    }

    /** Nacte N nejnovejsich e-mailu ze schranky; zpravy se stahuji paralelne (virtualni vlakna). */
    public List<MailMessage> latest(String userKey, String accessToken) {
        Gmail gmail = client(accessToken);
        try {
            var list = gmail.users().messages().list("me")
                .setQ("in:inbox")
                .setMaxResults((long) maxResults)
                .execute();
            if (list.getMessages() == null) {
                return List.of();
            }
            List<Future<MailMessage>> futures = new ArrayList<>();
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                for (Message ref : list.getMessages()) {
                    futures.add(executor.submit(() -> fetch(gmail, ref.getId())));
                }
            }
            List<MailMessage> result = new ArrayList<>();
            for (Future<MailMessage> f : futures) {
                MailMessage m = f.get();
                cache.put(cacheKey(userKey, m.id()), m);
                result.add(m);
            }
            return result;
        } catch (ExecutionException e) {
            throw translate(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Přerušeno");
        } catch (IOException e) {
            throw translate(e);
        }
    }

    /** Jedna zprava - nejdriv z cache (15 min), jinak z Gmailu. */
    public MailMessage one(String userKey, String accessToken, String id) {
        MailMessage cached = cache.get(cacheKey(userKey, id), MailMessage.class);
        if (cached != null) {
            return cached;
        }
        try {
            MailMessage m = fetch(client(accessToken), id);
            cache.put(cacheKey(userKey, id), m);
            return m;
        } catch (UncheckedIOException e) {
            throw translate(e.getCause());
        }
    }

    private MailMessage fetch(Gmail gmail, String id) {
        try {
            Message msg = gmail.users().messages().get("me", id).setFormat("full").execute();
            var payload = msg.getPayload();
            String body = MailTextExtractor.extract(payload);
            boolean truncated = body.length() > maxBodyChars;
            if (truncated) {
                body = body.substring(0, maxBodyChars);
            }
            Instant date = msg.getInternalDate() == null ? null : Instant.ofEpochMilli(msg.getInternalDate());
            return new MailMessage(
                msg.getId(),
                MailTextExtractor.header(payload, "From"),
                MailTextExtractor.header(payload, "To"),
                MailTextExtractor.header(payload, "Subject"),
                date,
                body,
                truncated);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Gmail client(String accessToken) {
        return new Gmail.Builder(TRANSPORT, GsonFactory.getDefaultInstance(),
            request -> request.getHeaders().setAuthorization("Bearer " + accessToken))
            .setApplicationName("Studijni asistent (Tym06)")
            .build();
    }

    private static String cacheKey(String userKey, String id) {
        return userKey + ":" + id;
    }

    private static ResponseStatusException translate(Throwable e) {
        if (e instanceof UncheckedIOException u) {
            e = u.getCause();
        }
        if (e instanceof GoogleJsonResponseException g) {
            if (g.getStatusCode() == 401) {
                return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Přihlášení vypršelo, přihlaste se znovu.");
            }
            if (g.getStatusCode() == 403) {
                return new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Google nepovolil čtení pošty. Při přihlášení je nutné povolit přístup ke Gmailu "
                        + "(nebo zapnout Gmail API v Google Cloud projektu).");
            }
            if (g.getStatusCode() == 404) {
                return new ResponseStatusException(HttpStatus.NOT_FOUND, "Zpráva nenalezena.");
            }
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Chyba při komunikaci s Gmailem.", e);
    }
}
