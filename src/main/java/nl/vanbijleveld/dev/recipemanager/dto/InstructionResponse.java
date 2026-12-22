package nl.vanbijleveld.dev.recipemanager.dto;

import nl.vanbijleveld.dev.recipemanager.enums.ActionEnum;

import java.util.List;
import java.util.UUID;

public record InstructionResponse(UUID id, Integer step, ActionEnum action, String description,
                                  List<IngredientResponse> ingredients, Integer duration, String appliance) {
}
