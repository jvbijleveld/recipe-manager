package nl.vanbijleveld.dev.recipemanager.service;

import jakarta.persistence.EntityManager;
import nl.vanbijleveld.dev.recipemanager.TestDatabaseConfiguration;
import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.enums.ActionEnum;
import nl.vanbijleveld.dev.recipemanager.enums.UnitEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Updates against a real PostgreSQL, because the mocked {@code RecipeServiceTest} cannot see
 * what JPA does with new child rows. Needs Docker; every test is rolled back.
 */
@SpringBootTest
@Import(TestDatabaseConfiguration.class)
@Transactional
class RecipeUpdateIntegrationTest {

    private static final String OWNER = "owner@example.com";

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private EntityManager entityManager;

    @Test
    void addedStepIsSavedWithItsIngredients() {
        var id = createRecipe();
        var step = existingStep(id);

        update(id, step, step(2, "Serve", ingredient(null, "Syrup", 3)));

        var saved = recipeService.getRecipeById(id).getInstructions();
        assertEquals(2, saved.size());
        var added = saved.stream().filter(s -> s.getStep() == 2).findFirst().orElseThrow();
        assertEquals("Serve", added.getDescription());
        assertEquals("Syrup", added.getIngredients().getFirst().getIngredientName());
        assertEquals(3, added.getIngredients().getFirst().getAmount());
    }

    @Test
    void addedIngredientIsSavedInExistingStep() {
        var id = createRecipe();
        var step = existingStep(id);
        step.getIngredients().add(ingredient(null, "Milk", 150));

        update(id, step);

        var names = existingStep(id).getIngredients().stream().map(Ingredient::getIngredientName).sorted().toList();
        assertEquals(List.of("Flour", "Milk"), names);
    }

    @Test
    void removedIngredientIsDeleted() {
        var id = createRecipe();
        var step = existingStep(id);
        step.getIngredients().add(ingredient(null, "Milk", 150));
        update(id, step);

        var withoutFlour = existingStep(id);
        withoutFlour.getIngredients().removeIf(i -> i.getIngredientName().equals("Flour"));
        update(id, withoutFlour);

        var names = existingStep(id).getIngredients().stream().map(Ingredient::getIngredientName).toList();
        assertEquals(List.of("Milk"), names);
        assertEquals(1, countRows("ingredient i join instruction s on s.id = i.instruction where s.recipe", id));
    }

    /** The frontend renumbers the remaining steps, so step 2 comes back as step 1, with its own ids. */
    @Test
    void removedFirstStepIsDeletedAndTheNextOneMovesUp() {
        var id = createRecipe();
        update(id, existingStep(id), step(2, "Serve", ingredient(null, "Syrup", 3)));
        var second = recipeService.getRecipeById(id).getInstructions().stream()
                .filter(s -> s.getStep() == 2).findFirst().orElseThrow();
        var syrupId = second.getIngredients().getFirst().getId();
        entityManager.clear();

        update(id, step(1, "Serve", ingredient(syrupId, "Syrup", 3)));

        var saved = recipeService.getRecipeById(id).getInstructions();
        assertEquals(1, saved.size());
        assertEquals("Serve", saved.getFirst().getDescription());
        assertEquals(List.of("Syrup"),
                saved.getFirst().getIngredients().stream().map(Ingredient::getIngredientName).toList());
        assertEquals(1, countRows("instruction where recipe", id));
    }

    /** An id in the create request must not overwrite, or change the owner of, an existing recipe. */
    @Test
    void createWithExistingIdLeavesThatRecipeUntouched() {
        var id = createRecipe();
        var originalName = recipeService.getRecipeById(id).getName();
        entityManager.clear();

        var hijack = Recipe.builder().id(id).name("Hijack " + id)
                .instructions(new ArrayList<>()).build();
        var createdId = recipeService.createNewRecipe(hijack, "mallory@example.com").getId();
        entityManager.flush();
        entityManager.clear();

        assertNotEquals(id, createdId);
        var original = recipeService.getRecipeById(id);
        assertEquals(OWNER, original.getCreatedBy());
        assertEquals(originalName, original.getName());
        assertEquals("Mix", original.getInstructions().getFirst().getDescription());
        assertEquals("Flour", original.getInstructions().getFirst().getIngredients().getFirst().getIngredientName());
        assertEquals("mallory@example.com", recipeService.getRecipeById(createdId).getCreatedBy());
    }

    @Test
    void deletedRecipeLeavesNoRowsBehind() {
        var id = createRecipe();

        recipeService.deleteRecipe(id, OWNER);
        entityManager.flush();

        assertEquals(0, countRows("recipe where id", id));
        assertEquals(0, countRows("instruction where recipe", id));
    }

    @Test
    void cookedRecipeCanBeDeleted() {
        var id = createRecipe();
        recipeService.registerRecipeMadeEvent(id, "someone-else@example.com");

        recipeService.deleteRecipe(id, OWNER);
        entityManager.flush();

        assertEquals(0, countRows("recipe where id", id));
        assertEquals(0, countRows("recipe_made_event where recipe", id));
    }

    @Test
    void madeSummaryCountsOnlyThisRecipe() {
        var id = createRecipe();
        var never = recipeService.getRecipeMadeSummary(id);
        assertEquals(0, never.count());
        assertNull(never.lastMadeAt());

        recipeService.registerRecipeMadeEvent(createRecipe(), OWNER);
        recipeService.registerRecipeMadeEvent(id, OWNER);
        var last = recipeService.registerRecipeMadeEvent(id, "someone-else@example.com");
        entityManager.flush();

        var summary = recipeService.getRecipeMadeSummary(id);
        assertEquals(2, summary.count());
        assertEquals(last.getMadeAt().truncatedTo(ChronoUnit.MILLIS),
                summary.lastMadeAt().truncatedTo(ChronoUnit.MILLIS));
    }

    @Test
    void lastMadePerRecipeHasOneRowPerMadeRecipe() {
        var made = createRecipe();
        var neverMade = createRecipe();
        recipeService.registerRecipeMadeEvent(made, OWNER);
        var last = recipeService.registerRecipeMadeEvent(made, OWNER);
        entityManager.flush();

        // Other recipes may exist in the database, so only look at our own.
        var rows = recipeService.findLastMadePerRecipe().stream()
                .filter(row -> List.of(made, neverMade).contains(row.recipeId())).toList();
        assertEquals(1, rows.size());
        assertEquals(made, rows.getFirst().recipeId());
        assertEquals(last.getMadeAt().truncatedTo(ChronoUnit.MILLIS),
                rows.getFirst().lastMadeAt().truncatedTo(ChronoUnit.MILLIS));
    }

    private int countRows(String fromAndColumn, UUID id) {
        return ((Number) entityManager.createNativeQuery("select count(*) from " + fromAndColumn + " = :id")
                .setParameter("id", id).getSingleResult()).intValue();
    }

    private UUID createRecipe() {
        var recipe = Recipe.builder().name("Test " + UUID.randomUUID()).serves(2)
                .instructions(new ArrayList<>(List.of(step(1, "Mix", ingredient(null, "Flour", 300))))).build();
        var id = recipeService.createNewRecipe(recipe, OWNER).getId();
        entityManager.flush();
        entityManager.clear();
        return id;
    }

    /** A detached copy of the first step, the way it arrives in a request body. */
    private Instruction existingStep(UUID recipeId) {
        var step = recipeService.getRecipeById(recipeId).getInstructions().getFirst();
        var copy = step(step.getStep(), step.getDescription(), step.getIngredients().stream()
                .map(i -> ingredient(i.getId(), i.getIngredientName(), i.getAmount())).toArray(Ingredient[]::new));
        entityManager.clear();
        return copy;
    }

    private void update(UUID id, Instruction... steps) {
        recipeService.updateRecipe(id, Recipe.builder().name("Updated " + id).serves(2)
                .instructions(List.of(steps)).build(), OWNER);
        entityManager.flush();
        entityManager.clear();
    }

    private static Instruction step(int number, String description, Ingredient... ingredients) {
        return Instruction.builder().step(number).description(description).action(ActionEnum.COOK)
                .duration(1).appliance("pan").ingredients(new ArrayList<>(List.of(ingredients))).build();
    }

    private static Ingredient ingredient(UUID id, String name, int amount) {
        return Ingredient.builder().id(id).ingredientName(name).amount(amount).unit(UnitEnum.GRAMS).build();
    }
}
