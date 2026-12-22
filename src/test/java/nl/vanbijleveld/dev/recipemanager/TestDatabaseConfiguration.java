package nl.vanbijleveld.dev.recipemanager;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * A throwaway PostgreSQL, set up by the same {@code init_db.sh} as the real one. So the tests run
 * with the limited rights of {@code recipe_user}, and a missing grant fails here first.
 * <p>
 * Not a {@code @ServiceConnection}: that would use the container's superuser for everything.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabaseConfiguration {

    private static final String APP_PASSWORD = "app-test";
    private static final String OWNER_PASSWORD = "owner-test";

    @Bean
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18.6-alpine")
                .withEnv("DB_PASSWORD", APP_PASSWORD)
                .withEnv("DB_FLYWAY_PASSWORD", OWNER_PASSWORD)
                .withCopyFileToContainer(MountableFile.forHostPath("docker/db/init_db.sh", 0755),
                        "/docker-entrypoint-initdb.d/init_db.sh");
    }

    /** Fills the placeholders of application.yml, and takes precedence over environment variables. */
    @Bean
    DynamicPropertyRegistrar databaseProperties(PostgreSQLContainer postgres) {
        return registry -> {
            registry.add("DB_HOST", postgres::getHost);
            registry.add("DB_PORT", () -> postgres.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT));
            registry.add("DB_USERNAME", () -> "recipe_user");
            registry.add("DB_PASSWORD", () -> APP_PASSWORD);
            registry.add("DB_FLYWAY_USERNAME", () -> "recipe_owner");
            registry.add("DB_FLYWAY_PASSWORD", () -> OWNER_PASSWORD);
        };
    }
}
