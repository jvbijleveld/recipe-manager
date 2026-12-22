package nl.vanbijleveld.dev.recipemanager.dto;

import java.time.LocalDateTime;

/** How often a recipe was made, by all users together. {@code lastMadeAt} is null if never. */
public record RecipeMadeSummary(long count, LocalDateTime lastMadeAt) {
}
