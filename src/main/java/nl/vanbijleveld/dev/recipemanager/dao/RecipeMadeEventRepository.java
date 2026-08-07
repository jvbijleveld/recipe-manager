package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.entity.RecipeMadeEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipeMadeEventRepository extends JpaRepository<RecipeMadeEvent, Long> {
}
