package nl.vanbijleveld.dev.recipemanager.config;

import java.util.List;
import java.util.Set;
import nl.vanbijleveld.dev.recipemanager.controller.RecipeController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class WebSecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${security.allowed-emails:}") Set<String> allowedEmails) {
        return http
                // Nothing here is cookie- or session-authenticated, so there is no CSRF
                // attack surface to protect. Measured: bearer-token requests are not
                // subject to CsrfFilter anyway, so this only affects anonymous writes,
                // which now get 401 (unauthenticated) rather than a misleading 403.
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/ping").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .anyRequest().access(new AllowedUsersAuthorizationManager(allowedEmails)))
                // The JwtDecoder is auto-configured from
                // spring.security.oauth2.resourceserver.jwt.issuer-uri (and .audiences).
                .oauth2ResourceServer(oauth2ResourceServer ->
                        oauth2ResourceServer.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${security.cors.allowed-origins:http://localhost:5173,http://localhost:5183}") List<String> allowedOrigins) {
        // Only needed when the frontend is served from another origin (Vite dev server).
        // Behind Traefik the frontend and /api share one origin, so CORS never kicks in.
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of(RecipeController.TOTAL_COUNT_HEADER));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

}
