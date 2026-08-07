package nl.vanbijleveld.dev.recipemanager.controller;

import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import nl.vanbijleveld.dev.recipemanager.service.RecipeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class RecipeController {

    @Autowired
    private RecipeService recipeService;

    @GetMapping(value = "/recipe")
    public List<Recipe> getAllRecipes() {
        return recipeService.findAllRecipes();
    }

    @GetMapping(value = "/recipe/{recipeId}")
    public Recipe getRecipe(@PathVariable Long recipeId) {
        return recipeService.getRecipeById(recipeId);
    }

    @PutMapping(value = "/recipe")
    public Recipe createRecipe(@RequestBody Recipe recipe, @AuthenticationPrincipal Jwt jwt) {
        return recipeService.createNewRecipe(recipe, jwt.getClaimAsString("email"));
    }

    @PostMapping(value = "/recipe/{recipeId}")
    public Recipe updateRecipe(@PathVariable Long recipeId, @RequestBody Recipe recipe, @AuthenticationPrincipal Jwt jwt) {
        return recipeService.updateRecipe(recipeId, recipe, jwt.getClaimAsString("email"));
    }

    @DeleteMapping(value = "/recipe/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRecipe(@PathVariable Long recipeId, @AuthenticationPrincipal Jwt jwt) {
        recipeService.deleteRecipe(recipeId, jwt.getClaimAsString("email"));
    }

    @PostMapping(value = "/recipe/{recipeId}/made")
    @ResponseStatus(HttpStatus.CREATED)
    public RecipeMadeEvent registerRecipeMade(@PathVariable Long recipeId, @AuthenticationPrincipal Jwt jwt) {
        return recipeService.registerRecipeMadeEvent(recipeId, jwt.getClaimAsString("email"));
    }

}
