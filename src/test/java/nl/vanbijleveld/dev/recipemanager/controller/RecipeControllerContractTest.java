package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.config.WebSecurityConfiguration;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.exceptions.ResourceNotFoundException;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static nl.vanbijleveld.dev.recipemanager.fixture.RecipeFixture.mockRecipe;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pins the JSON contract the clients rely on: field names, validation and error responses. */
@WebMvcTest(RecipeController.class)
@Import(WebSecurityConfiguration.class)
class RecipeControllerContractTest {

    private static final UUID RECIPE_ID = UUID.fromString("0b9f5c1e-6f0a-4d7e-9a53-2f1c8e4d7b60");
    private static final UUID INGREDIENT_ID = UUID.fromString("5d1f0a52-93a4-4f0e-8a51-0f6f5a1b7c11");
    private static final String EMAIL = "cook@example.com";

    private static final String VALID = """
            {"id":"%s","name":"Pancakes","description":"","serves":4,"createdBy":"someone-else@example.com",
             "instructions":[{"step":1,"action":"WHISK","description":"Mix","duration":0,"appliance":"",
               "ingredients":[{"id":"%s","ingredientName":"Salt","amount":0,"unit":"SNIF"}]}]}"""
            .formatted(RECIPE_ID, INGREDIENT_ID);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecipeService recipeService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void create_passesFieldsAndEmailFromToken_butNotTheId() throws Exception {
        when(recipeService.createNewRecipe(any(), any())).thenReturn(mockRecipe(RECIPE_ID));

        mockMvc.perform(json(put("/recipe"), VALID)).andExpect(status().isOk());

        var recipe = ArgumentCaptor.forClass(Recipe.class);
        verify(recipeService).createNewRecipe(recipe.capture(), eq(EMAIL));
        assertNull(recipe.getValue().getId());
        assertNull(recipe.getValue().getCreatedBy());
        assertEquals("Pancakes", recipe.getValue().getName());
        assertEquals("Mix", recipe.getValue().getInstructions().getFirst().getDescription());
    }

    /** Without the ingredient id, every update would replace all ingredients. */
    @Test
    void update_passesIngredientIdAndEmailFromToken() throws Exception {
        when(recipeService.updateRecipe(any(), any(), any())).thenReturn(mockRecipe(RECIPE_ID));

        mockMvc.perform(json(post("/recipe/{id}", RECIPE_ID), VALID)).andExpect(status().isOk());

        var recipe = ArgumentCaptor.forClass(Recipe.class);
        verify(recipeService).updateRecipe(eq(RECIPE_ID), recipe.capture(), eq(EMAIL));
        assertEquals(INGREDIENT_ID,
                recipe.getValue().getInstructions().getFirst().getIngredients().getFirst().getId());
    }

    @Test
    void responses_keepTheFieldNamesOfTheClients() throws Exception {
        var recipe = mockRecipe(RECIPE_ID);
        recipe.setCreatedBy(EMAIL);
        when(recipeService.getRecipeById(RECIPE_ID)).thenReturn(recipe);
        when(recipeService.getRecipeMadeSummary(RECIPE_ID)).thenReturn(new RecipeMadeSummary(2, null));

        mockMvc.perform(withToken(get("/recipe/{id}", RECIPE_ID)))
                .andExpect(jsonPath("$.id").value(RECIPE_ID.toString()))
                .andExpect(jsonPath("$.createdBy").value(EMAIL))
                .andExpect(jsonPath("$.instructions[0].step").value(1))
                .andExpect(jsonPath("$.instructions[0].action").value("ADD_INGREDIENT"))
                .andExpect(jsonPath("$.instructions[1].duration").value(300))
                .andExpect(jsonPath("$.instructions[0].ingredients[0].ingredientName").value("Flower"))
                .andExpect(jsonPath("$.instructions[0].ingredients[0].amount").value(300))
                .andExpect(jsonPath("$.instructions[0].ingredients[0].unit").value("GRAMS"));
        mockMvc.perform(withToken(get("/recipe/{id}/made", RECIPE_ID))).andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void list_isAPlainArrayWithTheTotalInAHeader() throws Exception {
        var summary = new RecipeSummary(RECIPE_ID, "Pancakes", "Sunday", 4, EMAIL, LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        when(recipeService.findRecipes(null, null)).thenReturn(new PageImpl<>(List.of(summary)));
        when(recipeService.findRecipes(1, 2)).thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(1, 2), 3));

        mockMvc.perform(withToken(get("/recipe")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(jsonPath("$[0].id").value(RECIPE_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("Pancakes"))
                .andExpect(jsonPath("$[0].description").value("Sunday"))
                .andExpect(jsonPath("$[0].serves").value(4))
                .andExpect(jsonPath("$[0].createdBy").value(EMAIL))
                .andExpect(jsonPath("$[0].createdAt").value("2026-01-02T03:04:05"));
        mockMvc.perform(withToken(get("/recipe?page=1&size=2")))
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,1000001", "size,0", "size,101"})
    void list_rejectsParametersOutOfRange(String parameter, String value) throws Exception {
        mockMvc.perform(withToken(get("/recipe").param(parameter, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(parameter));
        verifyNoInteractions(recipeService);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            name                                      | {"instructions":[]}
            name                                      | {"name":"  ","instructions":[]}
            instructions                              | {"name":"X"}
            serves                                    | {"name":"X","serves":0,"instructions":[]}
            instructions[0].step                      | {"name":"X","instructions":[{"ingredients":[]}]}
            instructions[0].ingredients               | {"name":"X","instructions":[{"step":1}]}
            instructions[0].duration                  | {"name":"X","instructions":[{"step":1,"duration":-1,"ingredients":[]}]}
            instructions[0].ingredients[0].ingredientName | {"name":"X","instructions":[{"step":1,"ingredients":[{}]}]}
            instructions[0].ingredients[0].amount     | {"name":"X","instructions":[{"step":1,"ingredients":[{"ingredientName":"A","amount":-1}]}]}
            stepsUnique                               | {"name":"X","instructions":[{"step":1,"ingredients":[]},{"step":1,"ingredients":[]}]}
            """)
    void invalidBody_isBadRequestNamingTheField(String field, String body) throws Exception {
        for (var request : List.of(put("/recipe"), post("/recipe/{id}", RECIPE_ID))) {
            mockMvc.perform(json(request, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        }
        verifyNoInteractions(recipeService);
    }

    @Test
    void textLongerThanItsColumn_isBadRequest() throws Exception {
        var body = """
                {"name":"%s","instructions":[{"step":1,"description":"%s","appliance":"%s",
                 "ingredients":[{"ingredientName":"%s"}]}]}"""
                .formatted("a".repeat(129), "a".repeat(513), "a".repeat(129), "a".repeat(129));

        mockMvc.perform(json(put("/recipe"), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(4));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            {oops
            {"name":"X","instructions":[null]}
            {"name":"X","instructions":[{"step":1,"action":"EXPLODE","ingredients":[]}]}
            """)
    void unreadableBody_isBadRequest(String body) throws Exception {
        mockMvc.perform(json(put("/recipe"), body)).andExpect(status().isBadRequest());
    }

    @Test
    void serviceErrors_becomeProblemDetails() throws Exception {
        when(recipeService.getRecipeById(RECIPE_ID))
                .thenThrow(new ResourceNotFoundException("not found"))
                .thenThrow(new IllegalStateException("internal detail"));
        when(recipeService.updateRecipe(any(), any(), any())).thenThrow(new ForbiddenException("not yours"));

        mockMvc.perform(withToken(get("/recipe/{id}", RECIPE_ID)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("not found"));
        mockMvc.perform(withToken(get("/recipe/{id}", RECIPE_ID)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
        mockMvc.perform(json(post("/recipe/{id}", RECIPE_ID), VALID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("not yours"));
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(j -> j.claim("email", EMAIL).claim("email_verified", true)));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return withToken(request).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
