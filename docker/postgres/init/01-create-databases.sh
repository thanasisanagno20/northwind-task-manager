#!/bin/sh
# Creates one database per consumer, each owned by its own login role, so Keycloak and the
# application cannot read or change each other's data (least privilege). Runs once, on the
# first start of an empty data volume (postgres image entrypoint behaviour).

# Stop on the first error (-e) and on use of an unset variable (-u).
set -eu

# Passwords come from the generated secret files (see docker/secrets/init-secrets.sh), never from the repo.
KEYCLOAK_DB_PASSWORD="$(cat /secrets/keycloak_db_password)"
APP_DB_PASSWORD="$(cat /secrets/app_db_password)"

# Run SQL as the superuser. ON_ERROR_STOP makes psql fail on the first SQL error instead of continuing.
# -v passes the passwords in as psql variables, so they never appear inside the SQL text itself.
# <<'SQL' starts a "here document": the lines up to SQL are sent to psql as input (the quotes mean the
# shell does not expand anything inside it).
psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v keycloak_password="$KEYCLOAK_DB_PASSWORD" \
  -v app_password="$APP_DB_PASSWORD" <<'SQL'
-- :'name' inserts a psql variable as a properly quoted string literal.
-- Keycloak's own login role and database; nobody else may connect to it.
CREATE ROLE keycloak LOGIN PASSWORD :'keycloak_password';
CREATE DATABASE keycloak OWNER keycloak;
REVOKE ALL ON DATABASE keycloak FROM PUBLIC;

-- The application's login role and database, separate from Keycloak's.
CREATE ROLE taskmanager LOGIN PASSWORD :'app_password';
CREATE DATABASE taskmanager OWNER taskmanager;
REVOKE ALL ON DATABASE taskmanager FROM PUBLIC;
SQL
