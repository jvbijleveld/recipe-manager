package nl.vanbijleveld.dev.recipemanager.dto;

import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;

import java.util.List;
import java.util.function.Function;

/** Translates between the API contract and the entities. */
public final class RecipeMapper {

    private RecipeMapper() {
    }

    public static Recipe toEntity(RecipeRequest request) {
        return Recipe.builder()
                .name(request.name())
                .description(request.description())
                .serves(request.serves())
                .instructions(mapAll(request.instructions(), RecipeMapper::toEntity))
                .build();
    }

    private static Instruction toEntity(InstructionRequest request) {
        return Instruction.builder()
                .step(request.step())
                .action(request.action())
                .description(request.description())
                .duration(request.duration())
                .appliance(request.appliance())
                .ingredients(mapAll(request.ingredients(), RecipeMapper::toEntity))
                .build();
    }

    private static Ingredient toEntity(IngredientRequest request) {
        return Ingredient.builder()
                .id(request.id())
                .ingredientName(request.ingredientName())
                .amount(request.amount())
                .unit(request.unit())
                .build();
    }

    public static RecipeResponse toResponse(Recipe recipe) {
        return new RecipeResponse(recipe.getId(), recipe.getName(),
                mapAll(recipe.getInstructions(), RecipeMapper::toResponse), recipe.getDescription(),
                recipe.getServes(), recipe.getCreatedBy(), recipe.getCreatedAt());
    }

    private static InstructionResponse toResponse(Instruction instruction) {
        return new InstructionResponse(instruction.getId(), instruction.getStep(), instruction.getAction(),
                instruction.getDescription(), mapAll(instruction.getIngredients(), RecipeMapper::toResponse),
                instruction.getDuration(), instruction.getAppliance());
    }

    private static IngredientResponse toResponse(Ingredient ingredient) {
        return new IngredientResponse(ingredient.getId(), ingredient.getIngredientName(),
                ingredient.getAmount(), ingredient.getUnit());
    }

    public static RecipeMadeEventResponse toResponse(RecipeMadeEvent event) {
        return new RecipeMadeEventResponse(event.getId(), event.getRecipeId(), event.getEmail(), event.getMadeAt());
    }

    private static <S, R> List<R> mapAll(List<S> source, Function<S, R> mapper) {
        return source == null ? List.of() : source.stream().map(mapper).toList();
    }
}
