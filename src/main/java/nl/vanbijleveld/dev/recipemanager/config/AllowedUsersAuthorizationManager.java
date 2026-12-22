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
 * Grants access only to authenticated JWTs whose {@code email} claim is on the allow-list.
 * <p>
 * Google signs ID tokens for <em>any</em> Google account, so a valid signature alone is not
 * enough once the API is reachable from the internet. An empty allow-list means "every
 * authenticated user" — convenient for local development, and logged loudly at startup.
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
            log.warn("security.allowed-emails is empty: every authenticated user is allowed");
        }
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        // Anonymous requests also carry an "authenticated" token, so require a JWT explicitly.
        if (!(authentication.get() instanceof JwtAuthenticationToken jwtAuth) || !jwtAuth.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        if (allowedEmails.isEmpty()) {
            return new AuthorizationDecision(true);
        }
        String email = jwtAuth.getToken().getClaimAsString("email");
        Boolean verified = jwtAuth.getToken().getClaimAsBoolean("email_verified");
        boolean allowed = email != null
                && !Boolean.FALSE.equals(verified)
                && allowedEmails.contains(email.toLowerCase(Locale.ROOT));
        return new AuthorizationDecision(allowed);
    }
}
