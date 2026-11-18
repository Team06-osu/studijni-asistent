package cz.osu.tym06.asistent.model;

import java.time.Instant;

/**
 * E-mail nacteny z Gmailu, uz prevedeny na cisty text (bez priloh).
 * Drzi se jen v pameti (cache max. 15 min), nikdy se neuklada do databaze.
 *
 * @param from  hlavicka Od (zobrazovaci jmeno + adresa) - do AI nikdy neodchazi (FR-19)
 * @param to    hlavicka Komu - pouzije se jen jako napoveda pro anonymizaci jmen
 */
public record MailMessage(String id, String from, String to, String subject, Instant date, String body,
                          boolean truncated) {
}
