package nl.vanbijleveld.dev.recipemanager.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** {@code createdBy} is the owner's e-mail address; the frontend uses it to show owner actions. */
public record RecipeResponse(UUID id, String name, List<InstructionResponse> instructions, String description,
                             Integer serves, String createdBy, LocalDateTime createdAt) {
}
