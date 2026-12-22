package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RecipeRepository extends JpaRepository<Recipe, UUID> {
}
