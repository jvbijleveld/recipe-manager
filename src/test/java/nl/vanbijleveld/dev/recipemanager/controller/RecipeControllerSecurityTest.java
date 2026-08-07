package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.config.WebSecurityConfiguration;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static nl.vanbijleveld.dev.recipemanager.fixture.RecipeFixture.mockRecipe;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
@Import(WebSecurityConfiguration.class)
class RecipeControllerSecurityTest {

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
        when(recipeService.createNewRecipe(any(), any())).thenReturn(mockRecipe(1L));

        mockMvc.perform(put("/recipe").with(jwt())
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
        mockMvc.perform(delete("/recipe/1").with(jwt()))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteRecipe_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(delete("/recipe/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerRecipeMade_withJwt_returnsCreated() throws Exception {
        when(recipeService.registerRecipeMadeEvent(any(), any())).thenReturn(RecipeMadeEvent.builder().id(1L).build());

        mockMvc.perform(post("/recipe/1/made").with(jwt()))
                .andExpect(status().isCreated());
    }

    @Test
    void registerRecipeMade_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(post("/recipe/1/made"))
                .andExpect(status().isUnauthorized());
    }

}
