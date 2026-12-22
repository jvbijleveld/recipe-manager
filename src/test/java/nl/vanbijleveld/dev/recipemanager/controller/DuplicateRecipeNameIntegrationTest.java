package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.TestDatabaseConfiguration;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Needs Docker. Not {@code @Transactional}: the unique index is only checked when
 * the request really commits. So it deletes its own recipes afterwards.
 */
@SpringBootTest
@Import(TestDatabaseConfiguration.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "security.allowed-emails=")
class DuplicateRecipeNameIntegrationTest {

    private static final String OWNER = "owner@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecipeService recipeService;

    private final List<UUID> created = new ArrayList<>();

    @AfterEach
    void deleteOwnRecipes() {
        created.forEach(id -> recipeService.deleteRecipe(id, OWNER));
    }

    @Test
    void duplicateNameIsConflictOnCreateAndUpdate() throws Exception {
        var taken = "Test " + UUID.randomUUID();
        createRecipe(taken);
        var other = createRecipe("Test " + UUID.randomUUID());

        expectConflict(put("/recipe"), taken);
        expectConflict(post("/recipe/{id}", other), taken);
    }

    private void expectConflict(MockHttpServletRequestBuilder request, String name) throws Exception {
        mockMvc.perform(request.with(jwt().jwt(j -> j.claim("email", OWNER).claim("email_verified", true)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"instructions\":[]}".formatted(name)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A recipe with this name already exists"));
    }

    private UUID createRecipe(String name) {
        var id = recipeService.createNewRecipe(
                Recipe.builder().name(name).instructions(new ArrayList<>()).build(), OWNER).getId();
        created.add(id);
        return id;
    }
}
