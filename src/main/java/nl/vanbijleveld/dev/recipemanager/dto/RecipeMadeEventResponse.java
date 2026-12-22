package nl.vanbijleveld.dev.recipemanager.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record RecipeMadeEventResponse(UUID id, UUID recipeId, String email, LocalDateTime madeAt) {
}
