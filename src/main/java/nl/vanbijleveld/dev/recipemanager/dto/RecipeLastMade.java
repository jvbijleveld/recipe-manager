package nl.vanbijleveld.dev.recipemanager.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** When a recipe was last made, by any user. */
public record RecipeLastMade(UUID recipeId, LocalDateTime lastMadeAt) {
}
