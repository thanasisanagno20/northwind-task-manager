#!/bin/bash
# Keycloak cannot read secrets from files by itself, so this wrapper exports them as environment
# variables for this one process and then starts Keycloak. The variables below are also what the
# realm file substitutes at import time (${...} placeholders), so no secret exists in the repository.
set -eu

secret() { cat "/secrets/$1"; }

export KC_DB_PASSWORD="$(secret keycloak_db_password)"
export KC_BOOTSTRAP_ADMIN_PASSWORD="$(secret keycloak_admin_password)"
export KC_BACKEND_CLIENT_SECRET="$(secret backend_client_secret)"
export ALICE_PASSWORD="$(secret demo_alice_password)"
export BOB_PASSWORD="$(secret demo_bob_password)"
export CAROL_PASSWORD="$(secret demo_carol_password)"
export DAVE_PASSWORD="$(secret demo_dave_password)"

exec /opt/keycloak/bin/kc.sh "$@"
