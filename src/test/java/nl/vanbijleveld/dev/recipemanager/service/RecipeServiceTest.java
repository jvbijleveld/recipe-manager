package nl.vanbijleveld.dev.recipemanager.service;

import nl.vanbijleveld.dev.recipemanager.dao.IngredientRepository;
import nl.vanbijleveld.dev.recipemanager.dao.InstructionRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeMadeEventRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeRepository;
import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.List;
import java.util.UUID;

import static java.util.Optional.ofNullable;
import static nl.vanbijleveld.dev.recipemanager.fixture.RecipeFixture.mockRecipe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Deliberately PER_METHOD (the default): PER_CLASS reuses one instance, so mocks
// are created once per class and stubs leak between test methods.
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class RecipeServiceTest {

    private static final UUID RECIPE_ID = UUID.fromString("0b9f5c1e-6f0a-4d7e-9a53-2f1c8e4d7b60");

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private InstructionRepository instructionRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private RecipeMadeEventRepository recipeMadeEventRepository;

    @InjectMocks
    private RecipeService recipeService;

    @Test
    void testFindRecipe_ok() {
        var mockRecipe = mockRecipe(RECIPE_ID);
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(ofNullable(mockRecipe));

        assertEquals(recipeService.getRecipeById(RECIPE_ID), mockRecipe);
    }

    @Test
    void testFindRecipe_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> recipeService.getRecipeById(RECIPE_ID));
    }

    @Test
    void testCreateRecipe_ignoresIdsAndOwnerFromRequest() {
        when(recipeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var flour = Ingredient.builder().id(UUID.randomUUID()).ingredientName("Flour").build();
        var mix = Instruction.builder().id(UUID.randomUUID()).step(1).ingredients(List.of(flour)).build();
        var incoming = Recipe.builder().id(RECIPE_ID).name("Pancakes").createdBy("owner@example.com")
                .instructions(List.of(mix)).build();

        var created = recipeService.createNewRecipe(incoming, "cook@example.com");

        assertNull(created.getId());
        assertEquals("cook@example.com", created.getCreatedBy());
        assertEquals("Pancakes", created.getName());
        var step = created.getInstructions().getFirst();
        assertNull(step.getId());
        assertEquals(1, step.getStep());
        assertNull(step.getIngredients().getFirst().getId());
        assertEquals("Flour", step.getIngredients().getFirst().getIngredientName());
    }

    @Test
    void testCreateRecipe_withoutInstructions() {
        when(recipeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var created = recipeService.createNewRecipe(Recipe.builder().name("Toast").build(), "cook@example.com");

        assertEquals(List.of(), created.getInstructions());
    }

    @Test
    void testUpdateRecipe_ok() {
        var existingRecipe = mockRecipe(RECIPE_ID);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(ofNullable(existingRecipe));

        var incoming = Recipe.builder().name("Updated Pancakes").instructions(List.of()).build();
        var result = recipeService.updateRecipe(RECIPE_ID, incoming, "owner@example.com");

        assertEquals("owner@example.com", result.getCreatedBy());
        assertEquals("Updated Pancakes", result.getName());
    }

    @Test
    void testUpdateRecipe_forbidden_whenNotOwner() {
        var existingRecipe = mockRecipe(RECIPE_ID);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(ofNullable(existingRecipe));

        var incoming = Recipe.builder().name("Updated Pancakes").instructions(List.of()).build();

        assertThrows(ForbiddenException.class,
                () -> recipeService.updateRecipe(RECIPE_ID, incoming, "someone-else@example.com"));
    }

    @Test
    void testDeleteRecipe_ok() {
        var existingRecipe = mockRecipe(RECIPE_ID);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(ofNullable(existingRecipe));

        recipeService.deleteRecipe(RECIPE_ID, "owner@example.com");

        verify(recipeMadeEventRepository).deleteByRecipeId(RECIPE_ID);
        verify(instructionRepository).deleteAll(existingRecipe.getInstructions());
        verify(recipeRepository).delete(existingRecipe);
    }

    @Test
    void testDeleteRecipe_forbidden_whenNotOwner(CapturedOutput output) {
        var existingRecipe = mockRecipe(RECIPE_ID);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(ofNullable(existingRecipe));

        assertThrows(ForbiddenException.class,
                () -> recipeService.deleteRecipe(RECIPE_ID, "someone-else@example.com"));
        assertTrue(output.getOut().contains("Access denied for someone-else@example.com: recipe " + RECIPE_ID));

        verify(recipeRepository, never()).delete(any());
    }

    @Test
    void testDeleteRecipe_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> recipeService.deleteRecipe(RECIPE_ID, "owner@example.com"));
    }

    @Test
    void testRegisterRecipeMadeEvent_ok() {
        when(recipeRepository.existsById(RECIPE_ID)).thenReturn(true);
        when(recipeMadeEventRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var event = recipeService.registerRecipeMadeEvent(RECIPE_ID, "cook@example.com");

        assertEquals(RECIPE_ID, event.getRecipeId());
        assertEquals("cook@example.com", event.getEmail());
    }

    @Test
    void testGetRecipeMadeSummary_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> recipeService.getRecipeMadeSummary(RECIPE_ID));
    }

    @Test
    void testRegisterRecipeMadeEvent_notFound() {
        when(recipeRepository.existsById(RECIPE_ID)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> recipeService.registerRecipeMadeEvent(RECIPE_ID, "cook@example.com"));
    }

}