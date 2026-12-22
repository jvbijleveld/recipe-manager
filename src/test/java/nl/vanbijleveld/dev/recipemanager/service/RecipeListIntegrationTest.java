package nl.vanbijleveld.dev.recipemanager.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import nl.vanbijleveld.dev.recipemanager.TestDatabaseConfiguration;
import nl.vanbijleveld.dev.recipemanager.dto.RecipeSummary;
import nl.vanbijleveld.dev.recipemanager.entity.Ingredient;
import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import nl.vanbijleveld.dev.recipemanager.entity.Recipe;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The recipe list against a real PostgreSQL. Needs Docker; every test is rolled back. */
@SpringBootTest
@Import(TestDatabaseConfiguration.class)
@Transactional
class RecipeListIntegrationTest {

    @Autowired
    private RecipeService recipeService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private List<UUID> createdInOrder;

    @BeforeEach
    void createFiveRecipes() {
        createdInOrder = IntStream.range(0, 5).mapToObj(i -> createRecipe()).toList();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void withoutParametersAllRecipesComeBackInOneQuery() {
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();

            var recipes = recipeService.findRecipes(null, null);

            assertEquals(createdInOrder, ids(recipes.getContent()));
            assertEquals(5, recipes.getTotalElements());
            assertEquals(1, statistics.getPrepareStatementCount());
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void pagesTogetherContainEveryRecipeOnce() {
        var pages = Stream.of(0, 1, 2).map(page -> recipeService.findRecipes(page, 2)).toList();

        assertEquals(List.of(2, 2, 1), pages.stream().map(page -> page.getContent().size()).toList());
        assertEquals(createdInOrder, pages.stream().flatMap(page -> ids(page.getContent()).stream()).toList());
        pages.forEach(page -> assertEquals(5, page.getTotalElements()));
    }

    @Test
    void pageAndSizeHaveADefaultWhenOnlyTheOtherIsGiven() {
        assertEquals(createdInOrder.subList(0, 3), ids(recipeService.findRecipes(null, 3).getContent()));
        assertEquals(20, recipeService.findRecipes(0, null).getSize());
    }

    private static List<UUID> ids(List<RecipeSummary> recipes) {
        return recipes.stream().map(RecipeSummary::id).toList();
    }

    private UUID createRecipe() {
        var step = Instruction.builder().step(1).description("Mix")
                .ingredients(List.of(Ingredient.builder().ingredientName("Flour").build())).build();
        return recipeService.createNewRecipe(Recipe.builder().name("Test " + UUID.randomUUID())
                .instructions(new ArrayList<>(List.of(step))).build(), "owner@example.com").getId();
    }
}
