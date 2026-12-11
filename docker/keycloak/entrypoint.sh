#!/bin/bash
# Keycloak cannot read secrets from files by itself, so this wrapper exports them as environment
# variables for this one process and then starts Keycloak. The variables below are also what the
# realm file substitutes at import time (${...} placeholders), so no secret exists in the repository.

# Stop on the first error (-e) and on use of an unset variable (-u).
set -eu

# secret <name>: prints the content of /secrets/<name> (the file the secrets-init job created).
secret() { cat "/secrets/$1"; }

# Password Keycloak uses to log in to its PostgreSQL database (Keycloak reads KC_DB_PASSWORD itself).
export KC_DB_PASSWORD="$(secret keycloak_db_password)"
# Password of the first admin account (read by Keycloak at its first start).
export KC_BOOTSTRAP_ADMIN_PASSWORD="$(secret keycloak_admin_password)"
# Secret of the backend's client; the realm file refers to it as ${KC_BACKEND_CLIENT_SECRET}.
export KC_BACKEND_CLIENT_SECRET="$(secret backend_client_secret)"
# The four demo passwords; the realm file refers to them as ${ALICE_PASSWORD}, ${BOB_PASSWORD}, ...
# (Keycloak stores only a salted hash of each after the import.)
export ALICE_PASSWORD="$(secret demo_alice_password)"
export BOB_PASSWORD="$(secret demo_bob_password)"
export CAROL_PASSWORD="$(secret demo_carol_password)"
export DAVE_PASSWORD="$(secret demo_dave_password)"

# Replace this shell with Keycloak itself (exec), passing on the arguments from docker compose
# ("start-dev --import-realm"). Using exec makes Keycloak process 1, so it receives stop signals.
exec /opt/keycloak/bin/kc.sh "$@"
