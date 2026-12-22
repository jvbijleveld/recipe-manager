package nl.vanbijleveld.dev.recipemanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import nl.vanbijleveld.dev.recipemanager.enums.UnitEnum;

import java.util.UUID;

/** {@code id} is only used on update, to match an ingredient that is already in the step. */
public record IngredientRequest(
        UUID id,
        @NotBlank @Size(max = 128) String ingredientName,
        @PositiveOrZero Integer amount,
        UnitEnum unit) {
}
