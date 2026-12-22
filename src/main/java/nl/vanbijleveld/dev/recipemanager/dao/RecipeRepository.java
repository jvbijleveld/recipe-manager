package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface RecipeRepository extends JpaRepository<Recipe, UUID> {

    @Query("""
            select new nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary(
                r.id, r.name, r.description, r.serves, r.createdBy, r.createdAt)
            from Recipe r""")
    Page<RecipeSummary> findSummaries(Pageable pageable);
}
