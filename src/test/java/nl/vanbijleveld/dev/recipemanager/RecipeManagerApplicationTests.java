package nl.vanbijleveld.dev.recipemanager;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestDatabaseConfiguration.class)
class RecipeManagerApplicationTests {

	@Test
	void contextLoads() {
	}

}
