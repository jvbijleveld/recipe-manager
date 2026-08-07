package nl.vanbijleveld.dev.recipemanager.service;

import nl.vanbijleveld.dev.recipemanager.dao.IngredientRepository;
import nl.vanbijleveld.dev.recipemanager.dao.InstructionRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeMadeEventRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeRepository;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static java.util.Optional.ofNullable;
import static nl.vanbijleveld.dev.recipemanager.fixture.RecipeFixture.mockRecipe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Deliberately PER_METHOD (the default): PER_CLASS reuses one instance, so mocks
// are created once per class and stubs leak between test methods.
@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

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
        var mockRecipe = mockRecipe(3L);
        when(recipeRepository.findById(3L)).thenReturn(ofNullable(mockRecipe));

        assertEquals(recipeService.getRecipeById(3L), mockRecipe);
    }

    @Test
    void testFindRecipe_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> recipeService.getRecipeById(3L));
    }

    @Test
    void testUpdateRecipe_ok() {
        var existingRecipe = mockRecipe(5L);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(5L)).thenReturn(ofNullable(existingRecipe));
        when(recipeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var incoming = Recipe.builder().name("Updated Pancakes").instructions(List.of()).build();
        var result = recipeService.updateRecipe(5L, incoming, "owner@example.com");

        assertEquals("owner@example.com", result.getCreatedBy());
        assertEquals("Updated Pancakes", result.getName());
    }

    @Test
    void testUpdateRecipe_forbidden_whenNotOwner() {
        var existingRecipe = mockRecipe(5L);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(5L)).thenReturn(ofNullable(existingRecipe));

        var incoming = Recipe.builder().name("Updated Pancakes").instructions(List.of()).build();

        assertThrows(ForbiddenException.class,
                () -> recipeService.updateRecipe(5L, incoming, "someone-else@example.com"));
    }

    @Test
    void testDeleteRecipe_ok() {
        var existingRecipe = mockRecipe(5L);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(5L)).thenReturn(ofNullable(existingRecipe));

        recipeService.deleteRecipe(5L, "owner@example.com");

        verify(instructionRepository).deleteAll(existingRecipe.getInstructions());
        verify(recipeRepository).delete(existingRecipe);
    }

    @Test
    void testDeleteRecipe_forbidden_whenNotOwner() {
        var existingRecipe = mockRecipe(5L);
        existingRecipe.setCreatedBy("owner@example.com");
        when(recipeRepository.findById(5L)).thenReturn(ofNullable(existingRecipe));

        assertThrows(ForbiddenException.class,
                () -> recipeService.deleteRecipe(5L, "someone-else@example.com"));

        verify(recipeRepository, never()).delete(any());
    }

    @Test
    void testDeleteRecipe_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> recipeService.deleteRecipe(5L, "owner@example.com"));
    }

    @Test
    void testRegisterRecipeMadeEvent_ok() {
        when(recipeRepository.existsById(5L)).thenReturn(true);
        when(recipeMadeEventRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var event = recipeService.registerRecipeMadeEvent(5L, "cook@example.com");

        assertEquals(5L, event.getRecipeId());
        assertEquals("cook@example.com", event.getEmail());
    }

    @Test
    void testRegisterRecipeMadeEvent_notFound() {
        when(recipeRepository.existsById(5L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> recipeService.registerRecipeMadeEvent(5L, "cook@example.com"));
    }

}