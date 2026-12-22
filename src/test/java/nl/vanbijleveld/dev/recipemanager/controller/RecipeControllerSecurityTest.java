package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.config.WebSecurityConfiguration;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static nl.vanbijleveld.dev.recipemanager.fixture.RecipeFixture.mockRecipe;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins the access-control contract of the write endpoints.
 * <p>
 * Measured behaviour with CSRF protection switched back on: a bearer-token request is
 * unaffected (still 200), a session/user-authenticated one gets 403, and an anonymous
 * one gets 403 instead of 401. So {@code csrf.disable()} does not unblock JWT clients —
 * it is here because a stateless bearer API has no CSRF attack surface, and it keeps
 * anonymous writes reporting 401 rather than a misleading 403.
 * <p>
 * {@code createRecipe_withoutToken_isUnauthorized} is the assertion that fails if CSRF
 * is ever re-enabled.
 */
@WebMvcTest(RecipeController.class)
@ExtendWith(OutputCaptureExtension.class)
@Import(WebSecurityConfiguration.class)
class RecipeControllerSecurityTest {

    private static final UUID RECIPE_ID = UUID.fromString("0b9f5c1e-6f0a-4d7e-9a53-2f1c8e4d7b60");

    private static final String EMAIL = "cook@example.com";

    private static final String NEW_RECIPE_JSON = """
            {"name":"Pancakes","instructions":[]}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecipeService recipeService;

    // Stands in for the decoder normally auto-configured from the issuer-uri, so the
    // test needs no reachable identity provider.
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void createRecipe_withJwt_returnsCreatedRecipe() throws Exception {
        when(recipeService.createNewRecipe(any(), any())).thenReturn(mockRecipe(RECIPE_ID));

        mockMvc.perform(put("/recipe").with(verifiedUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NEW_RECIPE_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void createRecipe_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(put("/recipe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NEW_RECIPE_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteRecipe_withJwt_returnsNoContent() throws Exception {
        mockMvc.perform(delete("/recipe/{id}", RECIPE_ID).with(verifiedUser()))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteRecipe_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(delete("/recipe/{id}", RECIPE_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerRecipeMade_withJwt_returnsCreated() throws Exception {
        when(recipeService.registerRecipeMadeEvent(any(), any())).thenReturn(RecipeMadeEvent.builder().id(UUID.randomUUID()).build());

        mockMvc.perform(post("/recipe/{id}/made", RECIPE_ID).with(verifiedUser()))
                .andExpect(status().isCreated());
    }

    @Test
    void registerRecipeMade_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(post("/recipe/{id}/made", RECIPE_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lastMade_isNotTreatedAsRecipeId() throws Exception {
        mockMvc.perform(get("/recipe/last-made").with(verifiedUser()))
                .andExpect(status().isOk());
    }

    @Test
    void getRecipe_withNonUuidId_isBadRequest() throws Exception {
        mockMvc.perform(get("/recipe/1").with(verifiedUser()))
                .andExpect(status().isBadRequest());
    }

    /** Recipes belong to an e-mail address, so this holds without an allow-list too. */
    @Test
    void tokenWithoutVerifiedEmail_isForbidden() throws Exception {
        for (var token : List.of(
                jwt(),
                jwt().jwt(j -> j.claim("email", EMAIL)),
                jwt().jwt(j -> j.claim("email", EMAIL).claim("email_verified", false)),
                jwt().jwt(j -> j.claim("email_verified", true)))) {
            mockMvc.perform(get("/recipe/{id}", RECIPE_ID).with(token)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(recipeService);
    }

    @Test
    void deletion_isLoggedOnlyWhenItSucceeded(CapturedOutput output) throws Exception {
        doThrow(new ForbiddenException("not yours")).doNothing().when(recipeService).deleteRecipe(any(), any());
        var logLine = "Recipe %s deleted by %s".formatted(RECIPE_ID, EMAIL);

        mockMvc.perform(delete("/recipe/{id}", RECIPE_ID).with(verifiedUser())).andExpect(status().isForbidden());
        assertFalse(output.getOut().contains(logLine));

        mockMvc.perform(delete("/recipe/{id}", RECIPE_ID).with(verifiedUser())).andExpect(status().isNoContent());
        assertTrue(output.getOut().contains(logLine));
    }

    private static JwtRequestPostProcessor verifiedUser() {
        return jwt().jwt(j -> j.claim("email", EMAIL).claim("email_verified", true));
    }

}
