# recipe-manager

REST API voor recepten: Spring Boot, Java 25 en PostgreSQL 18.

## Lokaal draaien

```sh
cp .env.example .env                       # vul de wachtwoorden en ALLOWED_EMAILS in
docker network create recipe-manager       # eenmalig
docker compose --env-file .env -f docker/docker-compose.yml up -d db

export JAVA_HOME=$(/usr/libexec/java_home -v 25)
set -a; . ./.env; set +a
./mvnw spring-boot:run                     # of: ./mvnw test
```

## Databasegebruikers

| Gebruiker | Waarvoor | Rechten |
|---|---|---|
| `postgres` | beheer | superuser |
| `recipe_owner` | Flyway-migraties | eigenaar van `recipe_schema` |
| `recipe_user` | de draaiende app | alleen rijen lezen en schrijven |

`docker/db/init_db.sh` maakt ze aan, maar alleen als de database nog leeg is. De wachtwoorden in
`.env` later wijzigen verandert dus niets in een bestaande database.

## Een bestaande database overzetten

Voor een database van vóór deze indeling, bijvoorbeeld op PostgreSQL 15 met `recipe_user` als
superuser. De oude gegevens in `docker/postgres-data` blijven staan, als terugvaloptie.

```sh
# 1. Dump, met de oude database nog actief
docker exec docker-db-1 pg_dump -U recipe_user -Fc -n recipe_schema recipe_manager > recipe.dump

# 2. Werk .env bij volgens .env.example en start de nieuwe, lege database
docker compose --env-file .env -f docker/docker-compose.yml up -d --wait db

# 3. Zet de gegevens terug, voordat de app voor het eerst start
docker exec -i docker-db-1 pg_restore -U postgres -d recipe_manager --role=recipe_owner \
  --no-owner --no-acl -n recipe_schema --single-transaction < recipe.dump
```
