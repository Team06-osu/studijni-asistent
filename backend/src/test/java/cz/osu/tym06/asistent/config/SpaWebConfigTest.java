package cz.osu.tym06.asistent.config;

import static org.assertj.core.api.Assertions.assertThat;

import cz.osu.tym06.asistent.config.SpaWebConfig.SpaFallbackResolver;
import org.junit.jupiter.api.Test;

/** Ktere cesty dostanou index.html (React Router) a ktere zustanou 404. */
class SpaWebConfigTest {

    @Test
    void clientRoutesFallBackToIndex() {
        assertThat(SpaFallbackResolver.isClientRoute("")).isTrue();
        assertThat(SpaFallbackResolver.isClientRoute("emails")).isTrue();
        assertThat(SpaFallbackResolver.isClientRoute("demo")).isTrue();
        assertThat(SpaFallbackResolver.isClientRoute("emails/abc123")).isTrue();
    }

    @Test
    void apiAndFilesStay404() {
        assertThat(SpaFallbackResolver.isClientRoute("api")).isFalse();
        assertThat(SpaFallbackResolver.isClientRoute("api/neexistuje")).isFalse();
        assertThat(SpaFallbackResolver.isClientRoute("assets/index-abc.js")).isFalse();
        assertThat(SpaFallbackResolver.isClientRoute("favicon.ico")).isFalse();
    }
}
