package nl.vanbijleveld.dev.recipemanager.service;

import lombok.AllArgsConstructor;
import nl.vanbijleveld.dev.recipemanager.dao.IngredientRepository;
import nl.vanbijleveld.dev.recipemanager.dao.InstructionRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeMadeEventRepository;
import nl.vanbijleveld.dev.recipemanager.dao.RecipeRepository;
import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import nl.vanbijleveld.dev.recipemanager.exceptions.ForbiddenException;
import nl.vanbijleveld.dev.recipemanager.exceptions.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class RecipeService {

    private final RecipeRepository recipeRepository;
    private final InstructionRepository instructionRepository;
    private final IngredientRepository ingredientRepository;
    private final RecipeMadeEventRepository recipeMadeEventRepository;

    public List<Recipe> findAllRecipes() {
        return recipeRepository.findAll().stream().toList();
    }

    public Recipe getRecipeById(Long recipeId) {
        return recipeRepository.findById(recipeId).orElseThrow(() -> recipeNotFound(recipeId));
    }

    public Recipe createNewRecipe(Recipe recipe, String createdBy) {
        recipe.setCreatedBy(createdBy);
        recipe.setCreatedAt(LocalDateTime.now());
        return recipeRepository.save(recipe);
    }

    public Recipe updateRecipe(Long id, Recipe recipe, String requestedBy) {
        var currentRecipe = recipeRepository.findById(id).orElseThrow(() -> recipeNotFound(id));

        if (!Objects.equals(currentRecipe.getCreatedBy(), requestedBy)) {
            throw new ForbiddenException("Recipe %d can only be updated by its owner".formatted(id));
        }

        currentRecipe.setName(recipe.getName());
        currentRecipe.setDescription(recipe.getDescription());
        currentRecipe.setServes(recipe.getServes());
        currentRecipe.setInstructions(mapInstructions(currentRecipe, recipe.getInstructions()));
        return recipeRepository.save(currentRecipe);
    }

    @Transactional
    public void deleteRecipe(Long id, String requestedBy) {
        var recipe = recipeRepository.findById(id).orElseThrow(() -> recipeNotFound(id));

        if (!Objects.equals(recipe.getCreatedBy(), requestedBy)) {
            throw new ForbiddenException("Recipe %d can only be deleted by its owner".formatted(id));
        }

        recipe.getInstructions().forEach(instruction -> ingredientRepository.deleteAll(instruction.getIngredients()));
        instructionRepository.deleteAll(recipe.getInstructions());
        recipeRepository.delete(recipe);
    }

    public RecipeMadeEvent registerRecipeMadeEvent(Long recipeId, String email) {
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

    private ResourceNotFoundException recipeNotFound(Long recipeId) {
        return new ResourceNotFoundException("Recipe %d not found".formatted(recipeId));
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
                        newInstruction.setIngredients(mapIngredients(newInstruction, instruction.getIngredients()));
                        return newInstruction;
                    }).orElseGet(() ->
                        Instruction.builder()
                                .step(instruction.getStep())
                                .action(instruction.getAction())
                                .duration(instruction.getDuration())
                                .appliance(instruction.getAppliance())
                                .ingredients(instruction.getIngredients())
                                .build()
                    )
        ).collect(Collectors.toList());
    }

    private List<Ingredient> mapIngredients(Instruction instruction, List<Ingredient> newIngredients) {
        return newIngredients.stream().map(ingredient ->
                instruction.getIngredients().stream()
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
                ).collect(Collectors.toList());
    }

}
