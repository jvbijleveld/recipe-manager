package nl.vanbijleveld.dev.recipemanager.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeLastMade;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeEventResponse;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMapper;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeRequest;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeResponse;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
public class RecipeController {

    public static final String CLAIMS_STRING = "email";
    public static final String TOTAL_COUNT_HEADER = "X-Total-Count";

    @Autowired
    private RecipeService recipeService;

    @GetMapping(value = "/recipe")
    public ResponseEntity<List<RecipeSummary>> getRecipes(
            @RequestParam(required = false) @Min(0) @Max(1_000_000) Integer page,
            @RequestParam(required = false) @Min(1) @Max(100) Integer size) {
        var recipes = recipeService.findRecipes(page, size);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(recipes.getTotalElements()))
                .body(recipes.getContent());
    }

    @GetMapping(value = "/recipe/last-made")
    public List<RecipeLastMade> getLastMadePerRecipe() {
        return recipeService.findLastMadePerRecipe();
    }

    @GetMapping(value = "/recipe/{recipeId}")
    public RecipeResponse getRecipe(@PathVariable UUID recipeId) {
        return RecipeMapper.toResponse(recipeService.getRecipeById(recipeId));
    }

    @PutMapping(value = "/recipe")
    public RecipeResponse createRecipe(@Valid @RequestBody RecipeRequest recipe, @AuthenticationPrincipal Jwt jwt) {
        return RecipeMapper.toResponse(
                recipeService.createNewRecipe(RecipeMapper.toEntity(recipe), jwt.getClaimAsString(CLAIMS_STRING)));
    }

    @PostMapping(value = "/recipe/{recipeId}")
    public RecipeResponse updateRecipe(@PathVariable UUID recipeId, @Valid @RequestBody RecipeRequest recipe,
                                       @AuthenticationPrincipal Jwt jwt) {
        return RecipeMapper.toResponse(recipeService.updateRecipe(
                recipeId, RecipeMapper.toEntity(recipe), jwt.getClaimAsString(CLAIMS_STRING)));
    }

    @DeleteMapping(value = "/recipe/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRecipe(@PathVariable UUID recipeId, @AuthenticationPrincipal Jwt jwt) {
        var email = jwt.getClaimAsString(CLAIMS_STRING);
        recipeService.deleteRecipe(recipeId, email);
        // Logged here and not in the service, because only now the transaction has committed.
        log.info("Recipe {} deleted by {}", recipeId, email);
    }

    @GetMapping(value = "/recipe/{recipeId}/made")
    public RecipeMadeSummary getRecipeMadeSummary(@PathVariable UUID recipeId) {
        return recipeService.getRecipeMadeSummary(recipeId);
    }

    @PostMapping(value = "/recipe/{recipeId}/made")
    @ResponseStatus(HttpStatus.CREATED)
    public RecipeMadeEventResponse registerRecipeMade(@PathVariable UUID recipeId, @AuthenticationPrincipal Jwt jwt) {
        return RecipeMapper.toResponse(
                recipeService.registerRecipeMadeEvent(recipeId, jwt.getClaimAsString(CLAIMS_STRING)));
    }

}
