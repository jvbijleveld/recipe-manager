package nl.vanbijleveld.dev.recipemanager.controller;

import jakarta.validation.Valid;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeLastMade;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeEventResponse;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMapper;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeRequest;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeResponse;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class RecipeController {

    public static final String CLAIMS_STRING = "email";
    @Autowired
    private RecipeService recipeService;

    @GetMapping(value = "/recipe")
    public List<RecipeResponse> getAllRecipes() {
        return recipeService.findAllRecipes().stream().map(RecipeMapper::toResponse).toList();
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
        recipeService.deleteRecipe(recipeId, jwt.getClaimAsString(CLAIMS_STRING));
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
