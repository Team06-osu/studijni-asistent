package cz.osu.tym06.asistent.config;

import cz.osu.tym06.asistent.anonymization.AllowedWords;
import cz.osu.tym06.asistent.anonymization.NameDictionary;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnonymizationConfig {

    /** Slovnik krestnich jmen (vcetne padu) - nacte se jednou pri startu. */
    @Bean
    NameDictionary nameDictionary() {
        return NameDictionary.loadDefault();
    }

    /** Povolena slova s velkym pismenem (Moodle, Ostrava...) - nacte se jednou pri startu. */
    @Bean
    AllowedWords allowedWords() {
        return AllowedWords.loadDefault();
    }
}
