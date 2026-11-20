package cz.osu.tym06.asistent.ai;

/** Volani AI selhalo (sit, timeout, chyba API, odmitnuti). */
public class AiCallException extends RuntimeException {
    public AiCallException(String message, Throwable cause) {
        super(message, cause);
    }
}
