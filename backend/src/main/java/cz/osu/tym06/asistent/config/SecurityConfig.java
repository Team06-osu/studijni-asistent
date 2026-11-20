package cz.osu.tym06.asistent.config;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Prihlaseni skolnim uctem Google (OAuth 2.0) a ochrana REST API.
 * Aplikace zada jen scope gmail.readonly - posta se nikdy nemeni ani neodesila.
 */
@Configuration
public class SecurityConfig {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            ClientRegistrationRepository clients,
                                            @Value("${app.frontend-url}") String frontendUrl) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/me").permitAll()
                // demo: rozbor vlozeneho textu bez Gmailu (nepracuje s daty prihlaseneho uzivatele)
                .requestMatchers("/api/demo/**").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            // REST API vraci 401 misto presmerovani na prihlasovaci stranku Googlu
            .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
            .oauth2Login(oauth -> oauth
                .authorizationEndpoint(a -> a.authorizationRequestResolver(loginHintResolver(clients)))
                .defaultSuccessUrl(frontendUrl + "/emails", true)
                .failureUrl(frontendUrl + "/?error=login"))
            .logout(logout -> logout
                .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher("/api/logout"))
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
            // CSRF token v cookie XSRF-TOKEN, React ho posila v hlavicce X-XSRF-TOKEN
            // (odhlaseni je vyjimka - jen konci session, nic nemeni; demo nepouziva session ani data uzivatele)
            .csrf(csrf -> csrf.spa().ignoringRequestMatchers(
                PathPatternRequestMatcher.withDefaults().matcher("/api/logout"),
                PathPatternRequestMatcher.withDefaults().matcher("/api/demo/**")));
        return http.build();
    }

    /**
     * E-mail zadany na uvodni strance se preda Googlu jako login_hint,
     * takze Google rovnou nabidne spravny ucet.
     */
    private OAuth2AuthorizationRequestResolver loginHintResolver(ClientRegistrationRepository clients) {
        var delegate = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return withHint(delegate.resolve(request), request);
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
                return withHint(delegate.resolve(request, registrationId), request);
            }

            private OAuth2AuthorizationRequest withHint(OAuth2AuthorizationRequest original, HttpServletRequest request) {
                String hint = request.getParameter("login_hint");
                if (original == null || hint == null || !EMAIL.matcher(hint.trim()).matches()) {
                    return original;
                }
                return OAuth2AuthorizationRequest.from(original)
                    .additionalParameters(p -> p.put("login_hint", hint.trim()))
                    .build();
            }
        };
    }
}
