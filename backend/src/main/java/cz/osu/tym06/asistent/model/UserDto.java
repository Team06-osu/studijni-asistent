package cz.osu.tym06.asistent.model;

/** Prihlaseny uzivatel (nebo authenticated=false). */
public record UserDto(boolean authenticated, String email, String name) {

    public static UserDto anonymous() {
        return new UserDto(false, null, null);
    }
}
