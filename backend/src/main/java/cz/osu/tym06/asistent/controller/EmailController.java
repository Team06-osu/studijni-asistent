package cz.osu.tym06.asistent.controller;

import cz.osu.tym06.asistent.model.AnonymizedEmailDto;
import cz.osu.tym06.asistent.model.EmailDto;
import cz.osu.tym06.asistent.service.MailAnalysisService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** REST API pro dashboard - Controller vrstvy MVC (View = React, Model = DTO + sluzby). */
@RestController
@RequestMapping("/api/emails")
public class EmailController {

    private static final Pattern GMAIL_ID = Pattern.compile("[A-Za-z0-9]{1,64}");

    private final MailAnalysisService service;

    public EmailController(MailAnalysisService service) {
        this.service = service;
    }

    /** N nejnovejsich e-mailu - puvodni text. */
    @GetMapping
    public List<EmailDto> latest(@RegisteredOAuth2AuthorizedClient("google") OAuth2AuthorizedClient client,
                                 @AuthenticationPrincipal OAuth2User user) {
        return service.latest(user.getName(), client.getAccessToken().getTokenValue());
    }

    /** Anonymizovana verze jednoho e-mailu (predmet + text). */
    @GetMapping("/{id}/anonymized")
    public AnonymizedEmailDto anonymized(@PathVariable String id,
                                         @RegisteredOAuth2AuthorizedClient("google") OAuth2AuthorizedClient client,
                                         @AuthenticationPrincipal OAuth2User user) {
        if (!GMAIL_ID.matcher(id).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Neplatné ID zprávy");
        }
        return service.anonymized(user.getName(), client.getAccessToken().getTokenValue(), id, userNames(user));
    }

    /** Jmeno prihlaseneho studenta se skryje vzdy ("Zdravime Akim"). */
    private static Set<String> userNames(OAuth2User user) {
        Set<String> names = new HashSet<>();
        for (String attr : new String[] {"name", "given_name", "family_name"}) {
            Object v = user.getAttribute(attr);
            if (v instanceof String s && !s.isBlank()) {
                names.add(s);
            }
        }
        return names;
    }
}
