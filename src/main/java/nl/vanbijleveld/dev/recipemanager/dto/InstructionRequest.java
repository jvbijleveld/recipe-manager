package nl.vanbijleveld.dev.recipemanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import nl.vanbijleveld.dev.recipemanager.enums.ActionEnum;

import java.util.List;

public record InstructionRequest(
        @NotNull @Positive Integer step,
        ActionEnum action,
        @Size(max = 512) String description,
        @NotNull List<@NotNull @Valid IngredientRequest> ingredients,
        @PositiveOrZero Integer duration,
        @Size(max = 128) String appliance) {
}
