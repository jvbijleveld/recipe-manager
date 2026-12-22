#!/bin/sh
# Runs once, as the postgres superuser, when the data directory is empty.
#   recipe_owner  owns the schema; only Flyway uses it
#   recipe_user   the running app: reads and writes rows, cannot change tables
set -e
: "${DB_PASSWORD:?set the password for recipe_user}"
: "${DB_FLYWAY_PASSWORD:?set the password for recipe_owner}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v app_password="$DB_PASSWORD" -v owner_password="$DB_FLYWAY_PASSWORD" <<'SQL'
CREATE ROLE recipe_owner LOGIN PASSWORD :'owner_password';
CREATE ROLE recipe_user LOGIN PASSWORD :'app_password';

CREATE DATABASE recipe_manager ENCODING 'UTF8';
REVOKE ALL ON DATABASE recipe_manager FROM PUBLIC;
GRANT CONNECT ON DATABASE recipe_manager TO recipe_owner, recipe_user;
ALTER DATABASE recipe_manager SET search_path = recipe_schema;

\connect recipe_manager
CREATE SCHEMA recipe_schema AUTHORIZATION recipe_owner;
GRANT USAGE ON SCHEMA recipe_schema TO recipe_user;
-- Also covers tables that later migrations add.
ALTER DEFAULT PRIVILEGES FOR ROLE recipe_owner IN SCHEMA recipe_schema
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO recipe_user;
SQL
