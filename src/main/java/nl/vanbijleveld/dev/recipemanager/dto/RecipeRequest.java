package nl.vanbijleveld.dev.recipemanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * What a client may set on a recipe. Deliberately without id, createdBy and createdAt; those are
 * ignored when sent. The lists are required, so that leaving one out can never delete its rows.
 */
public record RecipeRequest(
        @NotBlank @Size(max = 128) String name,
        @NotNull List<@NotNull @Valid InstructionRequest> instructions,
        String description,
        @Positive Integer serves) {

    /** Steps are matched by number on update, so a duplicate would overwrite another step. */
    @AssertTrue(message = "step numbers must be unique")
    public boolean isStepsUnique() {
        if (instructions == null) {
            return true;
        }
        var seen = new HashSet<Integer>();
        return instructions.stream().filter(Objects::nonNull).map(InstructionRequest::step)
                .filter(Objects::nonNull).allMatch(seen::add);
    }
}
