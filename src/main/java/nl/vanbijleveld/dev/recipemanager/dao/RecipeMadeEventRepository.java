package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.dto.RecipeLastMade;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary;
import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RecipeMadeEventRepository extends JpaRepository<RecipeMadeEvent, UUID> {

    void deleteByRecipeId(UUID recipeId);

    @Query("""
            select new nl.vanbijleveld.dev.recipemanager.dto.RecipeMadeSummary(count(e), max(e.madeAt))
            from RecipeMadeEvent e where e.recipeId = :recipeId""")
    RecipeMadeSummary summarizeByRecipeId(@Param("recipeId") UUID recipeId);

    @Query("""
            select new nl.vanbijleveld.dev.recipemanager.dto.RecipeLastMade(e.recipeId, max(e.madeAt))
            from RecipeMadeEvent e group by e.recipeId""")
    List<RecipeLastMade> findLastMadePerRecipe();
}
