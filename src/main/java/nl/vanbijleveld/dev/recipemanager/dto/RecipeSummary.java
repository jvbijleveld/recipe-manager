package nl.vanbijleveld.dev.recipemanager.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** A recipe in the list: everything except the instructions, so the list takes a single query. */
public record RecipeSummary(UUID id, String name, String description, Integer serves, String createdBy,
                            LocalDateTime createdAt) {
}
