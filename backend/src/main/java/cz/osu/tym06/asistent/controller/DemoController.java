package cz.osu.tym06.asistent.controller;

import cz.osu.tym06.asistent.ai.MailAiPipeline;
import cz.osu.tym06.asistent.model.AnalysisDto;
import cz.osu.tym06.asistent.service.MailAnalysisService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demo bez Gmailu: rozbor vlozeneho e-mailu stejnou pipeline jako u Gmailu
 * (anonymizace se znackami -> AI -> validace -> doplneni udaju zpet).
 * Nic se neuklada.
 */
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final MailAiPipeline pipeline;
    private final MailAnalysisService mail;

    public DemoController(MailAiPipeline pipeline, MailAnalysisService mail) {
        this.pipeline = pipeline;
        this.mail = mail;
    }

    /**
     * @param from    hlavicka Od, napr. "Mgr. Pavel Smolka &lt;pavel.smolka@osu.cz&gt;" (nepovinne, jen napoveda
     *                pro anonymizaci - do AI nikdy neodchazi)
     * @param subject predmet
     * @param body    text e-mailu
     */
    public record DemoEmail(@Size(max = 300) String from,
                            @Size(max = 300) String subject,
                            @NotBlank @Size(max = 4000) String body) {
    }

    @PostMapping("/analyze")
    public AnalysisDto analyze(@Valid @RequestBody DemoEmail email) {
        Set<String> known = mail.knownNames(email.from(), null, Set.of());
        return pipeline.analyze(email.subject(), email.body(), known, Instant.now());
    }
}
