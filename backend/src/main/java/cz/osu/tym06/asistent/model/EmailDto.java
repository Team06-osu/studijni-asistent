package cz.osu.tym06.asistent.model;

import java.time.Instant;

/** E-mail pro dashboard (puvodni text). */
public record EmailDto(String id, String from, String subject, Instant date, String body, boolean truncated) {

    public static EmailDto of(MailMessage m) {
        return new EmailDto(m.id(), m.from(), m.subject(), m.date(), m.body(), m.truncated());
    }
}
