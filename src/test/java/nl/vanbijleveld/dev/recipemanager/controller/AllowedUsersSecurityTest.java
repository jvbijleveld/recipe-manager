package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.config.WebSecurityConfiguration;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins the e-mail allow-list: with {@code security.allowed-emails} set, a valid JWT for
 * any other Google account is rejected with 403.
 */
@ExtendWith(OutputCaptureExtension.class)
@WebMvcTest({RecipeController.class, PublicController.class})
@Import(WebSecurityConfiguration.class)
@TestPropertySource(properties = "security.allowed-emails=Cook@Example.com, chef@example.com")
class AllowedUsersSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecipeService recipeService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void allowedEmail_isOk() throws Exception {
        when(recipeService.findRecipes(null, null)).thenReturn(Page.empty());

        mockMvc.perform(get("/recipe").with(jwt().jwt(j -> j
                        .claim("email", "chef@example.com")
                        .claim("email_verified", true))))
                .andExpect(status().isOk());
    }

    @Test
    void allowedEmail_isMatchedCaseInsensitively() throws Exception {
        when(recipeService.findRecipes(null, null)).thenReturn(Page.empty());

        mockMvc.perform(get("/recipe").with(jwt().jwt(j -> j
                        .claim("email", "COOK@example.com")
                        .claim("email_verified", true))))
                .andExpect(status().isOk());
    }

    @Test
    void otherEmail_isForbiddenAndLogged(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/recipe").with(jwt().jwt(j -> j
                        .claim("email", "stranger@example.com")
                        .claim("email_verified", true))))
                .andExpect(status().isForbidden());

        assertTrue(output.getOut().contains(
                "Access denied for stranger@example.com: not on the allow-list (GET /recipe)"));
    }

    @Test
    void unverifiedEmail_isForbidden() throws Exception {
        mockMvc.perform(get("/recipe").with(jwt().jwt(j -> j
                        .claim("email", "chef@example.com")
                        .claim("email_verified", false))))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowedEmailWithoutVerifiedClaim_isForbidden() throws Exception {
        mockMvc.perform(get("/recipe").with(jwt().jwt(j -> j.claim("email", "chef@example.com"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenWithoutEmail_isForbidden() throws Exception {
        mockMvc.perform(get("/recipe").with(jwt()))
                .andExpect(status().isForbidden());
    }

    @Test
    void noToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/recipe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ping_isPublic() throws Exception {
        mockMvc.perform(get("/ping")).andExpect(status().isOk());
    }
}
