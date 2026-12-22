package nl.vanbijleveld.dev.recipemanager.config;

import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Grants access only to authenticated JWTs with a verified {@code email} that is on the allow-list.
 * <p>
 * Google signs ID tokens for <em>any</em> Google account, so a valid signature alone is not
 * enough once the API is reachable from the internet. An empty allow-list means "every
 * user with a verified e-mail address" — convenient for local development, and logged loudly at startup.
 */
@Slf4j
public class AllowedUsersAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final Set<String> allowedEmails;

    public AllowedUsersAuthorizationManager(Set<String> allowedEmails) {
        this.allowedEmails = allowedEmails.stream()
                .map(String::trim)
                .filter(email -> !email.isEmpty())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        if (this.allowedEmails.isEmpty()) {
            log.warn("security.allowed-emails is empty: every user with a verified e-mail address is allowed");
        }
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        // Anonymous requests also carry an "authenticated" token, so require a JWT explicitly.
        if (!(authentication.get() instanceof JwtAuthenticationToken jwtAuth) || !jwtAuth.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        String email = jwtAuth.getToken().getClaimAsString("email");
        // Also without an allow-list: recipes belong to an e-mail address, so it must be proven.
        if (email == null || !Boolean.TRUE.equals(jwtAuth.getToken().getClaimAsBoolean("email_verified"))) {
            return deny(context, email, "no verified e-mail address in token");
        }
        if (!allowedEmails.isEmpty() && !allowedEmails.contains(email.toLowerCase(Locale.ROOT))) {
            return deny(context, email, "not on the allow-list");
        }
        return new AuthorizationDecision(true);
    }

    private static AuthorizationDecision deny(RequestAuthorizationContext context, String email, String reason) {
        // The raw URI is still percent-encoded, so it cannot forge extra log lines.
        log.warn("Access denied for {}: {} ({} {})", email, reason,
                context.getRequest().getMethod(), context.getRequest().getRequestURI());
        return new AuthorizationDecision(false);
    }
}
