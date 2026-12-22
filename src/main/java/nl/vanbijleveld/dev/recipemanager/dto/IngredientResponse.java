package nl.vanbijleveld.dev.recipemanager.dto;

import nl.vanbijleveld.dev.recipemanager.enums.UnitEnum;

import java.util.UUID;

public record IngredientResponse(UUID id, String ingredientName, Integer amount, UnitEnum unit) {
}
