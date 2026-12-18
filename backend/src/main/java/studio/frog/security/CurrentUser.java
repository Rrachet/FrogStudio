package studio.frog.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import studio.frog.domain.AppUser;
import studio.frog.repo.AppUserRepository;
import studio.frog.web.ApiException;

@Component
public class CurrentUser {
    private final AppUserRepository users;

    public CurrentUser(AppUserRepository users) { this.users = users; }

    /** Loads the signed-in user, rejecting tokens for accounts that were deactivated after login. */
    public AppUser require(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) throw ApiException.unauthorized();
        AppUser u = users.findById(Long.valueOf(jwt.getSubject())).orElseThrow(ApiException::unauthorized);
        if (!u.isActive()) throw ApiException.unauthorized();
        return u;
    }
}
