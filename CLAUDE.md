# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Spring Boot 4.1 / Java 25 REST API for managing recipes (name, instructions, ingredients), backed by PostgreSQL with Flyway migrations. Built with Maven.

## Commands

Requires **Java 25** — the build fails on older JDKs. The wrapper is `distributionType=only-script`, so `./mvnw` downloads Maven itself; no local Maven install needed.

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 25)   # required; JDK 17/18 will not build

./mvnw clean verify           # full build + tests + coverage check; needs Docker
./mvnw test                   # run all tests
./mvnw test -Dtest=RecipeServiceTest                       # run a single test class
./mvnw test -Dtest=RecipeServiceTest#testFindRecipe_ok      # run a single test method
set -a; . ./.env; set +a; ./mvnw spring-boot:run   # run locally against the docker-compose Postgres
```

Lombok is wired through `<annotationProcessorPaths>` in `pom.xml`, not just the compile classpath. This is **required** on JDK 23+, which no longer discovers annotation processors implicitly — remove it and every Lombok-generated getter/builder silently disappears, producing a wall of "cannot find symbol" errors.

### Running locally against Docker Postgres

`docker/docker-compose.yml` runs Traefik + Postgres + the API image (`jvbijleveld/recepten-api`). For local development run just the `db` service; `README.md` has the commands, including how to move an older database over. Compose reads the project-root `.env` (template: `.env.example`) and refuses to start while a password or `ALLOWED_EMAILS` is missing.

Postgres is published on `127.0.0.1:5435`, while `application.yml` defaults `DB_PORT` to `5432` — load `.env` or pass `DB_PORT=5435`, or you may silently hit a different project's database. Inside the Docker network the api container uses `db:5432`.

`docker/db/init_db.sh` creates the database, the schema and two roles, only on an empty data volume: `recipe_owner` owns the schema and runs Flyway, `recipe_user` is the running app and can only read and write rows. Never run the app as a superuser or as the owner. `application.yml` still defaults the Flyway user to `recipe_user`, for deployments that predate this split.

```sh
sh scripts/build-images.sh api   # build the API jar into a Docker image (linux/arm64) and push it
sh scripts/build-images.sh db    # build the Postgres image (with init_db.sh baked in) and push it
sh scripts/deploy-stack.sh       # docker compose up -d for the full stack (traefik + db + api)
sh scripts/deploy-stack.sh stop  # docker compose down
```

`scripts/` is gitignored. Never commit secrets there or elsewhere: early commits contain Google client secrets from this script.

## Architecture

### Package layout (`nl.vanbijleveld.dev.recipemanager`)

- `entity` — JPA entities: `Recipe` 1—* `Instruction` 1—* `Ingredient`. All `@OneToMany` associations use `cascade = CascadeType.PERSIST` only with `orphanRemoval = true` (no `MERGE`/`REMOVE`).
- `dao` — Spring Data repositories. `RecipeRepository.findSummaries` reads the list without instructions, in one query.
- `service` — `RecipeService` contains all business logic.
- `controller` — `RecipeController` (`/recipe`) and `PublicController` (`/ping`, unauthenticated health check).
- `config` — `WebSecurityConfiguration` (JWT resource-server security) and `GlobalExceptionHandler` (`@ControllerAdvice`).
- `dto` — the API contract: `RecipeRequest`/`RecipeResponse` and their nested records, translated by `RecipeMapper` in the controller. Never expose or accept an entity directly. Bean Validation limits on the requests must match the column sizes in the migrations.
- `exceptions` — `ResourceNotFoundException` (`404`) and `ForbiddenException` (`403`), mapped by `GlobalExceptionHandler`. All errors are RFC 9457 `ProblemDetail`s; invalid fields are listed under `errors`, and a duplicate recipe name (index `recipe_uidx`) gives `409`.
- `enums` — `ActionEnum` (instruction actions) and `UnitEnum` (ingredient units), persisted via `@Enumerated(EnumType.STRING)`.

### Update logic is manual, not cascaded

Because the entity associations only cascade `PERSIST`, `RecipeService.updateRecipe` cannot rely on JPA to merge child rows on save. Instead it manually reconciles the object graph:

- `mapInstructions` matches incoming `Instruction`s to existing ones by their **`step`** number (not id), mutates matches in place, and builds new `Instruction` entities for anything unmatched.
- `mapIngredients` does the same for `Ingredient`s, matched by **`id`**.

`updateRecipe` is `@Transactional` and deliberately does **not** call `save()`: that would `merge()` the recipe and, without `CascadeType.MERGE`, store new steps/ingredients as empty rows. `RecipeUpdateIntegrationTest` guards this (needs Docker).

Any other change to update semantics needs to be handled explicitly in this reconciliation code. Children missing from the incoming payload are deleted through `orphanRemoval`; this only works because `replaceAll` changes the managed collection in place, so never replace it with a setter.

### REST verbs are non-standard

`RecipeController` uses `PUT /recipe` to **create** a recipe and `POST /recipe/{id}` to **update** one — the inverse of typical REST convention. Keep this in mind when adding endpoints so behavior stays consistent with the existing API, or flag it if changing it.

`GET /recipe` returns a plain array of `RecipeSummary` (no instructions) with the total in `X-Total-Count`. Paging is opt-in through `page` (from 0) and `size` (max 100): without them it returns everything, because the web app and the MCP server search and count in the full list.

### Security

`WebSecurityConfiguration` configures the app as an OAuth2 **resource server** validating JWTs against the issuer in `spring.security.oauth2.resourceserver.jwt.issuer-uri` (`application.yml`, currently Google's issuer). Every endpoint requires a valid bearer JWT except `/ping`. The token must also have `email_verified: true` (even with an empty `ALLOWED_EMAILS`, because recipes are owned by e-mail address), so tests need `jwt()` with both the `email` and `email_verified` claims. Denied access (403) and deletions are logged with the e-mail address.

The `JwtDecoder` is **auto-configured from the issuer-uri property** — do not wire one by hand. Boot wraps it in a lazy supplier, whereas calling `JwtDecoders.fromIssuerLocation(...)` inside the bean method forces OIDC discovery during context refresh and makes startup fail whenever the identity provider is unreachable.

CSRF is disabled and sessions are `STATELESS`. Measured behaviour if CSRF is re-enabled: bearer-token requests are unaffected, but anonymous writes return `403` instead of `401`. `RecipeControllerSecurityTest` pins this contract.

### Database

- Postgres, with all application tables living in a dedicated `recipe_schema` schema (not `public`); `search_path` is set at the database level in `docker/db/init_db.sh`.
- All primary and foreign keys are `uuid` (Java `UUID`, `GenerationType.UUID`); `V003__ids_to_uuid.sql` converted them from `serial`/`bigint`. UUIDs are random, so never sort by id to get creation order.
- Schema changes go through Flyway migrations in `src/main/resources/db/migration`, named `V<n>__description.sql` (e.g. `V001__build_tables.sql`). Add new migrations rather than editing existing ones.
- `application.yml` is env-var driven for both `spring.datasource` and `spring.flyway` (`DB_HOST`, `DB_PORT`, `DB_USERNAME`/`DB_FLYWAY_USERNAME`, `DB_PASSWORD`/`DB_FLYWAY_PASSWORD`), defaulting to `localhost:5432` with user `recipe_user`.
- `server.servlet.context-path` defaults to `/api` (overridable via `API_PREFIX`), so all controller mappings are served under `/api/...` outside of tests. Use Spring's `${VAR:default}` placeholder syntax here, **not** shell-style `${VAR:-default}` — the latter yields a literal `-/api`, which Tomcat rejects at startup with "Context path must start with '/'". `API_PREFIX` must include the leading slash.

### Tests

JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`), fixtures built via `RecipeFixture` (a static builder for a full `Recipe` → `Instruction` → `Ingredient` graph). `RecipeServiceTest` mocks `RecipeRepository` directly rather than using `@SpringBootTest`/`@DataJpaTest` — prefer this lighter-weight style for new service tests.

Do **not** add `@TestInstance(Lifecycle.PER_CLASS)` to a Mockito test: mocks are then created once per class and stubs leak between methods, producing order-ded spendent failures. `RecipeServiceTest` relies on the default per-method lifecycle.

Web-layer tests use `@WebMvcTest`, which in Boot 4 lives in `org.springframework.boot.webmvc.test.autoconfigure` and comes from the separate `spring-boot-starter-webmvc-test` dependency — `spring-boot-starter-test` alone no longer provides it. Use `@MockitoBean` (not the removed `@MockBean`), and note that `@SpringBootTest` no longer auto-configures MockMvc; add `@AutoConfigureMockMvc` explicitly if you need it there. `RecipeManagerApplicationTests` is a bare context-load smoke test.

Tests that need a database use `@SpringBootTest` with `@Import(TestDatabaseConfiguration.class)`: a Testcontainers PostgreSQL set up by `docker/db/init_db.sh`, with the app connecting as the limited `recipe_user`. They need a running Docker and never touch the local database.

`./mvnw verify` fails below 85% line coverage (JaCoCo). `.github/workflows/ci.yml` runs it, plus an OSV-Scanner job on a CycloneDX SBOM of the runtime dependencies.
