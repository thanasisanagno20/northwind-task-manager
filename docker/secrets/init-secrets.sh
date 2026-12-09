#!/bin/sh
# Generates every secret of the stack once, on the first start, into the shared `secrets` volume.
# Nothing secret is committed to the repository: values are random per installation, existing
# files are never overwritten (so restarts keep working), and `docker compose down -v` resets them.
set -eu

dir=/secrets
mkdir -p "$dir/backend"
chmod 755 "$dir" "$dir/backend"

# 32 random alphanumeric characters (no shell, URL or Keycloak-substitution special characters).
random() {
  head -c 96 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | cut -c1-"${1:-32}"
}

# make_secret <file> [length]: creates the file only if it does not exist yet.
make_secret() {
  if [ ! -s "$dir/$1" ]; then
    random "${2:-32}" > "$dir/$1"
    # Readable by the service accounts of the other containers (postgres, keycloak, backend);
    # the volume itself is reachable only from containers of this stack.
    chmod 444 "$dir/$1"
  fi
}

make_secret postgres_superuser_password
make_secret keycloak_db_password
make_secret app_db_password
make_secret keycloak_admin_password
make_secret backend_client_secret
for user in alice bob carol dave; do
  make_secret "demo_${user}_password" 16
done

# Spring Boot reads this directory as a configuration tree (spring.config.import=configtree:...):
# every file name is a property name, every file content its value.
cp "$dir/app_db_password" "$dir/backend/spring.datasource.password"
cp "$dir/backend_client_secret" "$dir/backend/app.keycloak.client-secret"
chmod 444 "$dir/backend/"*

cat <<MSG

==================== Northwind Task Manager: credentials of this installation ====================
App          http://localhost:4200
  alice (assigner)   $(cat "$dir/demo_alice_password")
  bob   (assignee)   $(cat "$dir/demo_bob_password")
  carol (assignee)   $(cat "$dir/demo_carol_password")
  dave  (assignee)   $(cat "$dir/demo_dave_password")
Keycloak     http://localhost:8080   admin / $(cat "$dir/keycloak_admin_password")
These values are random per installation. To see them again:
  docker compose logs secrets-init
To generate new ones (this also deletes all data):  docker compose down -v
==================================================================================================

MSG
