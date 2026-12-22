package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {
}
