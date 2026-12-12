# Operations guide

How to run, inspect, back up and reset the stack. For design background see `docs/architecture.md`; for the reasons behind
the choices see `docs/decisions.md` (ADR-003, ADR-019).

## Services and ports
| Service | Purpose | Address (this computer only) |
|---|---|---|
| frontend | Angular app + `/api` proxy (nginx) | http://localhost:4200 |
| keycloak | login, tokens, users | http://localhost:8080 |
| backend | REST API (Swagger UI) | http://localhost:8081 |
| postgres | databases `taskmanager` and `keycloak` | not published (see below) |
| secrets-init | creates the random passwords, then exits | none |

## Everyday commands
```bash
docker compose up --build --wait   # start everything and wait until all services are healthy
docker compose ps                  # state and health of each service
docker compose logs -f backend     # follow one service's log
docker compose logs secrets-init   # show the demo logins again
docker compose stop                # stop, keep data and passwords
docker compose start               # start again
docker compose down                # remove containers, keep data and passwords
docker compose down -v             # remove everything, including data and passwords (full reset)
```

## Health checks
- Backend: `http://localhost:8081/actuator/health` must answer `UP`.
- Keycloak: `/health/ready` on the management port 9000 (inside the container).
- Frontend: the home page answers 200.
Compose waits for these before starting the next service.

## Database access for development
The database port is not published. Start with the override to reach it from the host on `127.0.0.1:5432`:
```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up
```

## Backup and restore (application database)
```bash
# Backup to a file on this computer
docker compose exec -T postgres sh -c 'PGPASSWORD="$(cat /secrets/app_db_password)" pg_dump -h 127.0.0.1 -U taskmanager taskmanager' > taskmanager-backup.sql

# Restore into an empty database (after a full reset and a new start)
docker compose exec -T postgres sh -c 'PGPASSWORD="$(cat /secrets/app_db_password)" psql -h 127.0.0.1 -U taskmanager taskmanager' < taskmanager-backup.sql
```
Keycloak data lives in the separate `keycloak` database; users and roles are re-created from `keycloak/northwind-realm.json` after a reset.

## Secrets
- Generated once into the `secrets` volume by `secrets-init`; existing files are never overwritten, so restarts keep working.
- A full reset (`down -v`) creates new random passwords and an empty database.
- The backend only sees its own two secrets; the other services mount what they need read-only.

## Upgrading
- Dependency and base-image updates arrive as Dependabot pull requests; CI must pass before merging.
- Changing an already applied Flyway migration makes the backend refuse to start on an existing database. Add a new migration instead; for local data, `docker compose down -v` resets.

## Not production-ready (known)
Keycloak runs in `start-dev` over HTTP, and the secrets are volume files. For production: Keycloak `start` with a real hostname and TLS,
TLS and HSTS at nginx, updated redirect URIs/issuer/CSP, a secrets manager, regular backups and monitoring.
