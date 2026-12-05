package cz.osu.tym06.asistent.config;

import java.io.IOException;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Frontend (React build z Vite) je v jaru v {@code classpath:/static} a servíruje ho Spring Boot,
 * takze cela aplikace bezi z jedne adresy (localhost:8080).
 *
 * <p>React Router resi cesty v prohlizeci (/emails, /demo). Pri obnoveni stranky na podstrance
 * se ale prohlizec zepta serveru na /emails - takovy soubor neexistuje, proto se vrati index.html
 * a React si cestu vyresi sam. Vyjimky (zustane 404):
 * <ul>
 *   <li>{@code /api/**} - REST API (neznamy endpoint ma vratit chybu, ne HTML),</li>
 *   <li>cesty s priponou souboru (chybejici /assets/x.js nesmi vratit HTML).</li>
 * </ul>
 * OAuth cesty (/oauth2/**, /login/oauth2/**) obslouzi Spring Security driv, nez sem dojdou.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
            .addResourceLocations("classpath:/static/")
            .resourceChain(true)
            .addResolver(new SpaFallbackResolver());
    }

    static final class SpaFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource requested = location.createRelative(resourcePath);
            if (requested.exists() && requested.isReadable()) {
                return requested;
            }
            if (!isClientRoute(resourcePath)) {
                return null;
            }
            Resource index = location.createRelative("index.html");
            return index.exists() && index.isReadable() ? index : null;
        }

        /** /emails, /demo, / -> ano; /api/..., /assets/app.js, /favicon.ico -> ne. */
        static boolean isClientRoute(String path) {
            if (path.equals("api") || path.startsWith("api/")) {
                return false;
            }
            String last = path.substring(path.lastIndexOf('/') + 1);
            return !last.contains(".");
        }
    }
}
