package studio.frog.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import studio.frog.config.FrogProperties;
import studio.frog.domain.AppUser;
import studio.frog.repo.AppUserRepository;
import studio.frog.security.CurrentUser;
import studio.frog.security.JwtService;
import studio.frog.security.RateLimiter;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    // Compared against when the email is unknown, so response time doesn't reveal which accounts exist.
    private final String dummyHash;

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final RateLimiter limiter;
    private final CurrentUser current;
    private final FrogProperties props;

    public AuthController(AppUserRepository users, PasswordEncoder encoder, JwtService jwt, RateLimiter limiter, CurrentUser current, FrogProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limiter = limiter;
        this.current = current;
        this.props = props;
        this.dummyHash = encoder.encode("frog-dummy-password-for-timing");
    }

    public record LoginRequest(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 200) String password) {}

    @PostMapping("/login")
    @Transactional
    public Map<String, Object> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        limiter.check("login", http, props.rateLimit().loginPer15min(), Duration.ofMinutes(15));
        AppUser u = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        boolean ok = encoder.matches(req.password(), u == null ? dummyHash : u.getPasswordHash());
        if (u == null || !ok || !u.isActive()) throw ApiException.badRequest("Email or password is incorrect");
        u.setLastLoginAt(Instant.now());
        JwtService.Issued t = jwt.issue(u);
        return Map.of("token", t.token(), "expiresAt", t.expiresAt().toString(), "user", Views.user(u));
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public Map<String, Object> me(Authentication auth) {
        return Views.user(current.require(auth));
    }

    public record PasswordChange(@NotBlank String currentPassword, @NotBlank @Size(min = 10, max = 200) String newPassword) {}

    @PostMapping("/password")
    @Transactional
    public Map<String, Object> changePassword(@Valid @RequestBody PasswordChange req, Authentication auth) {
        AppUser u = current.require(auth);
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) throw ApiException.badRequest("Current password is incorrect");
        u.setPasswordHash(encoder.encode(req.newPassword()));
        return Map.of("success", true);
    }
}
