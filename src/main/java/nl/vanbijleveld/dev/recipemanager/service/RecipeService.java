package nl.vanbijleveld.dev.recipemanager.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.vanbijleveld.dev.recipemanager.dao.IngredientRepository;
import nl.vanbijleveld.dev.recipemanager.dao.InstructionRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeMadeEventRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeRepository;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeLastMade;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary;
import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.exceptions.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@AllArgsConstructor
public class RecipeService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    /** Oldest first. The id makes the order unique, so no recipe is skipped or repeated between pages. */
    private static final Sort LIST_ORDER = Sort.by("createdAt", "id");

    private final RecipeRepository recipeRepository;
    private final InstructionRepository instructionRepository;
    private final IngredientRepository ingredientRepository;
    private final RecipeMadeEventRepository recipeMadeEventRepository;

    /**
     * Without page and size this returns all recipes: the clients search and count in the full
     * list, so a default page size would silently hide recipes from them.
     */
    public Page<RecipeSummary> findRecipes(Integer page, Integer size) {
        var pageable = page == null && size == null
                ? Pageable.unpaged(LIST_ORDER)
                : PageRequest.of(page == null ? 0 : page, size == null ? DEFAULT_PAGE_SIZE : size, LIST_ORDER);
        return recipeRepository.findSummaries(pageable);
    }

    public Recipe getRecipeById(UUID recipeId) {
        return recipeRepository.findById(recipeId).orElseThrow(() -> recipeNotFound(recipeId));
    }

    /**
     * Copies the allowed fields instead of saving the request body itself: with an id in the body,
     * save() would merge() it and overwrite the existing recipe, whoever owns it.
     */
    public Recipe createNewRecipe(Recipe recipe, String createdBy) {
        var newRecipe = Recipe.builder()
                .name(recipe.getName())
                .description(recipe.getDescription())
                .serves(recipe.getServes())
                .instructions(new ArrayList<>())
                .createdBy(createdBy)
                .createdAt(LocalDateTime.now())
                .build();
        newRecipe.getInstructions().addAll(mapInstructions(newRecipe, emptyIfNull(recipe.getInstructions())));
        return recipeRepository.save(newRecipe);
    }

    @Transactional
    public Recipe updateRecipe(UUID id, Recipe recipe, String requestedBy) {
        var currentRecipe = recipeRepository.findById(id).orElseThrow(() -> recipeNotFound(id));

        requireOwner(currentRecipe, requestedBy, "updated");

        currentRecipe.setName(recipe.getName());
        currentRecipe.setDescription(recipe.getDescription());
        currentRecipe.setServes(recipe.getServes());
        replaceAll(currentRecipe.getInstructions(), mapInstructions(currentRecipe, recipe.getInstructions()));
        // No save(): currentRecipe is managed, so the commit writes the changes and persists new
        // children. save() would merge() it, and without CascadeType.MERGE that replaces new steps
        // and ingredients by empty rows.
        return currentRecipe;
    }

    @Transactional
    public void deleteRecipe(UUID id, String requestedBy) {
        var recipe = recipeRepository.findById(id).orElseThrow(() -> recipeNotFound(id));

        requireOwner(recipe, requestedBy, "deleted");

        recipeMadeEventRepository.deleteByRecipeId(id);
        recipe.getInstructions().forEach(instruction -> ingredientRepository.deleteAll(instruction.getIngredients()));
        instructionRepository.deleteAll(recipe.getInstructions());
        recipeRepository.delete(recipe);
    }

    public RecipeMadeEvent registerRecipeMadeEvent(UUID recipeId, String email) {
        if (!recipeRepository.existsById(recipeId)) {
            throw recipeNotFound(recipeId);
        }

        var event = RecipeMadeEvent.builder()
                .recipeId(recipeId)
                .email(email)
                .madeAt(LocalDateTime.now())
                .build();

        return recipeMadeEventRepository.save(event);
    }

    public RecipeMadeSummary getRecipeMadeSummary(UUID recipeId) {
        if (!recipeRepository.existsById(recipeId)) {
            throw recipeNotFound(recipeId);
        }
        return recipeMadeEventRepository.summarizeByRecipeId(recipeId);
    }

    /** Recipes that were never made are not in the list. */
    public List<RecipeLastMade> findLastMadePerRecipe() {
        return recipeMadeEventRepository.findLastMadePerRecipe();
    }

    private static void requireOwner(Recipe recipe, String requestedBy, String action) {
        if (!Objects.equals(recipe.getCreatedBy(), requestedBy)) {
            log.warn("Access denied for {}: recipe {} can only be {} by its owner", requestedBy, recipe.getId(), action);
            throw new ForbiddenException("Recipe %s can only be %s by its owner".formatted(recipe.getId(), action));
        }
    }

    private ResourceNotFoundException recipeNotFound(UUID recipeId) {
        return new ResourceNotFoundException("Recipe %s not found".formatted(recipeId));
    }

    /**
     * Changes the managed collection in place, so orphanRemoval deletes the children that are no
     * longer in it. Assigning a new list with a setter makes Hibernate throw instead.
     */
    private static <T> void replaceAll(List<T> managed, List<T> updated) {
        managed.clear();
        managed.addAll(updated);
    }

    private static <T> List<T> emptyIfNull(List<T> list) {
        return list == null ? List.of() : list;
    }

    private List<Instruction> mapInstructions(Recipe recipe, List<Instruction> newInstructions) {

       return newInstructions.stream().map(instruction ->
            recipe.getInstructions().stream()
                    .filter(ci -> Objects.equals(ci.getStep(), instruction.getStep()))
                    .findFirst().map(newInstruction -> {
                        newInstruction.setDescription(instruction.getDescription());
                        newInstruction.setAction(instruction.getAction());
                        newInstruction.setDuration(instruction.getDuration());
                        newInstruction.setAppliance(instruction.getAppliance());
                        replaceAll(newInstruction.getIngredients(),
                                mapIngredients(newInstruction.getIngredients(), instruction.getIngredients()));
                        return newInstruction;
                    }).orElseGet(() ->
                        Instruction.builder()
                                .step(instruction.getStep())
                                .action(instruction.getAction())
                                .description(instruction.getDescription())
                                .duration(instruction.getDuration())
                                .appliance(instruction.getAppliance())
                                .ingredients(mapIngredients(List.of(), emptyIfNull(instruction.getIngredients())))
                                .build()
                    )
        ).toList();
    }

    private List<Ingredient> mapIngredients(List<Ingredient> currentIngredients, List<Ingredient> newIngredients) {
        return newIngredients.stream().map(ingredient ->
                currentIngredients.stream()
                        .filter(ing -> Objects.equals(ing.getId(), ingredient.getId()))
                        .findFirst().map(newIngredient -> {
                            newIngredient.setIngredientName(ingredient.getIngredientName());
                            newIngredient.setAmount(ingredient.getAmount());
                            newIngredient.setUnit(ingredient.getUnit());
                            return newIngredient;
                        }).orElseGet(() -> Ingredient.builder()
                                    .ingredientName(ingredient.getIngredientName())
                                    .amount(ingredient.getAmount())
                                    .unit(ingredient.getUnit())
                                    .build()
                        )
                ).toList();
    }

}
