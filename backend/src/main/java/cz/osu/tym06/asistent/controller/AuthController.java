package cz.osu.tym06.asistent.controller;

import cz.osu.tym06.asistent.model.UserDto;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    /** Je uzivatel prihlasen? Pouziva React pri startu. */
    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal OAuth2User user) {
        if (user == null) {
            return UserDto.anonymous();
        }
        return new UserDto(true, user.getAttribute("email"), user.getAttribute("name"));
    }
}
