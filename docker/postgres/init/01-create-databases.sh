#!/bin/sh
# Creates one database per consumer, each owned by its own login role, so Keycloak and the
# application cannot read or change each other's data (least privilege). Runs once, on the
# first start of an empty data volume (postgres image entrypoint behaviour).
set -eu

# Passwords come from the generated secret files (see docker/secrets/init-secrets.sh), never from the repo.
KEYCLOAK_DB_PASSWORD="$(cat /secrets/keycloak_db_password)"
APP_DB_PASSWORD="$(cat /secrets/app_db_password)"

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v keycloak_password="$KEYCLOAK_DB_PASSWORD" \
  -v app_password="$APP_DB_PASSWORD" <<'SQL'
CREATE ROLE keycloak LOGIN PASSWORD :'keycloak_password';
CREATE DATABASE keycloak OWNER keycloak;
REVOKE ALL ON DATABASE keycloak FROM PUBLIC;

CREATE ROLE taskmanager LOGIN PASSWORD :'app_password';
CREATE DATABASE taskmanager OWNER taskmanager;
REVOKE ALL ON DATABASE taskmanager FROM PUBLIC;
SQL
