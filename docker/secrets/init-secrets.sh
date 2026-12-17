#!/bin/sh
# Generates every secret of the stack once, on the first start, into the shared `secrets` volume.
# Infrastructure secrets are random per installation and are not committed to the repository. Only the four
# demo users have fixed, public passwords (also listed in the README), so that they can be tried at once.
# Existing files are never overwritten (so restarts keep working), and `docker compose down -v` resets them.

# -e: stop at the first command that fails. -u: treat an unset variable as an error (catches typos).
set -eu

# The mounted volume where all secret files live (shared with the other containers).
dir=/secrets
# Create the directory for the backend's own files (-p: no error if it already exists).
mkdir -p "$dir/backend"
# 755 = everyone may enter and list the directories; only root may change them.
chmod 755 "$dir" "$dir/backend"

# 32 random alphanumeric characters (no shell, URL or Keycloak-substitution special characters).
# Function: takes the wanted length as first argument (default 32).
random() {
  # Read 96 random bytes from the kernel, base64-encode them, keep only letters and digits
  # (tr -dc deletes everything else) and cut the result to the wanted length.
  head -c 96 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | cut -c1-"${1:-32}"
}

# make_secret <file> [length]: creates the file only if it does not exist yet.
make_secret() {
  # -s = file exists and is not empty. We only generate when it is missing, so a restart never
  # changes a password that other services (or an existing database) already use.
  if [ ! -s "$dir/$1" ]; then
    # Write the random value into the file.
    random "${2:-32}" > "$dir/$1"
    # Readable by the service accounts of the other containers (postgres, keycloak, backend);
    # the volume itself is reachable only from containers of this stack.
    chmod 444 "$dir/$1"
  fi
}

# One secret per purpose (least privilege: each service gets its own password).
# The PostgreSQL superuser, used only to create the databases.
make_secret postgres_superuser_password
# Password of the "keycloak" database role.
make_secret keycloak_db_password
# Password of the "taskmanager" database role used by the backend.
make_secret app_db_password
# Password of the Keycloak administrator account.
make_secret keycloak_admin_password
# The backend's client secret for the Keycloak Admin API (client credentials).
make_secret backend_client_secret
# Demo user passwords are fixed and documented in the README: for this local demo only, never for real use.
for user in alice bob carol dave; do
  # Write the file only when it is missing, so it always matches what Keycloak imported.
  if [ ! -s "$dir/demo_${user}_password" ]; then
    # The value is the user name followed by "-demo", for example alice-demo (printf adds no newline).
    printf '%s-demo' "$user" > "$dir/demo_${user}_password"
    # Readable by the Keycloak container, like the other secret files.
    chmod 444 "$dir/demo_${user}_password"
  fi
done

# Spring Boot reads this directory as a configuration tree (spring.config.import=configtree:...):
# every file name is a property name, every file content its value.
# The backend only gets copies of the two secrets it needs, under the property names it expects.
cp "$dir/app_db_password" "$dir/backend/spring.datasource.password"
cp "$dir/backend_client_secret" "$dir/backend/app.keycloak.client-secret"
chmod 444 "$dir/backend/"*

# Print the demo logins once, in a banner, so the person starting the stack can sign in.
# $(cat ...) inserts the file contents into the text. Run `docker compose logs secrets-init` to see it again.
cat <<MSG

==================== Northwind Task Manager: credentials of this installation ====================
App          http://localhost:4200
  alice (assigner)   $(cat "$dir/demo_alice_password")
  bob   (assignee)   $(cat "$dir/demo_bob_password")
  carol (assignee)   $(cat "$dir/demo_carol_password")
  dave  (assignee)   $(cat "$dir/demo_dave_password")
Keycloak     http://localhost:8080   admin / $(cat "$dir/keycloak_admin_password")
The demo users' passwords are fixed (see README); the admin password is random. To see them again:
  docker compose logs secrets-init
To start over (this deletes all data):             docker compose down -v
==================================================================================================

MSG
