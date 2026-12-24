# Local nopCommerce Test Environment

This Compose stack runs the seeded nopCommerce 5.00.1 test store with SQL Server 2022. It is intended for local and CI test use. SQL is published only on host loopback; the web app remains available at `http://127.0.0.1:5000`. Both services join the shared `docker_qa-network` bridge so a containerized Jenkins agent can reach them by service name.

## Upgrade from 4.90.8

Wait for active tests to finish. Stop the old storefront with `docker stop nopcommerce_web`, then run the bootstrap below. The v5 stack uses new SQL and App_Data volumes. The old volumes stay intact for rollback. Bootstrap restores the original 4.90.8 backup into the new volume and enables only Check / Money Order with explicit payment selection. The v5 application migrates the schema and plugins at startup. Refresh the Jenkins QA_DB_ID from the newly generated `.qa-db-id` before running tests.

## Start the stack

Run these commands from the repository root in Bash (Git Bash or WSL on Windows):

```bash
test -f .env || cp .env.example .env
# Set DB_USER=sa for the disposable development stack and a unique DB_PASSWORD. Set ADMIN_EMAIL and ADMIN_PASSWORD
# to credentials belonging to the seeded nopCommerce database.
bash docker/bootstrap-aut.sh
```

`docker/bootstrap-aut.sh` reads `DB_PASSWORD` and `DB_USER` from the process environment or the root `.env` file, starts Compose, restores the bundled baseline database when needed, and waits for the storefront health check. Hosted CI generates a disposable SQL password for each isolated job.

Validate the resolved Compose configuration without starting containers:

```bash
docker compose --env-file .env -f docker/docker-compose.yml config --quiet
```

The SQL password is required; Compose fails before startup if `DB_PASSWORD` is missing. Do not commit `.env`. The starter template intentionally contains blank credential fields.

## Inspect and stop

```bash
docker compose --env-file .env -f docker/docker-compose.yml ps
docker compose --env-file .env -f docker/docker-compose.yml logs -f nopcommerce_web
docker compose --env-file .env -f docker/docker-compose.yml logs -f nopcommerce_database
docker compose --env-file .env -f docker/docker-compose.yml down
```

To discard the test database and app state, use `docker compose --env-file .env -f docker/docker-compose.yml down -v` before starting the bootstrap script again. This deletes the named Docker volumes.

## Configuration and ports

- Storefront: `http://127.0.0.1:5000`
- MSSQL: `127.0.0.1:1433` (not exposed to other host interfaces)
- Database: `nopcommerce_db`; Docker service name: `nopcommerce_database`
- The shared Docker network `docker_qa-network` is created by the bootstrap script. Attach a containerized Jenkins agent to this network to reach the app and database by service name.
- The app receives its connection string through `ConnectionStrings__ConnectionString`; no database password is stored in the tracked seed appsettings file.
- `ADMIN_EMAIL` and `ADMIN_PASSWORD` are test-runner credentials and must match an account in the seeded database. They do not configure the store's admin account.

Use the documented loopback ports. Resolve port conflicts before starting the Docker stack.


## Test environment identity

Bootstrap restores only an absent database after checking the seed digest. SQL errors stop the script. An existing database must contain the expected schema and active MacBook slug. Bootstrap writes its database GUID to the ignored root file `.qa-db-id` after the storefront becomes ready. Rerun bootstrap after recreating volumes. Do not copy this file between environments. SQL cleanup is limited to the isolated local stack. If an existing seed is unexpected, stop and inspect it without overwriting the database.

The runner accepts loopback port 5000 or the internal `nopcommerce_web` service. SQL uses the corresponding loopback or `nopcommerce_database` host. Inventory compensation matches the order, generated billing email and latest stock history. Run only one build against a shared store. Test activity can still create anonymous sessions, stock history and queued notifications.

## Seed maintenance

Record the source version, schema, synthetic data review and checksum for every seed revision. Store only an independently reviewed disposable database. To initialize a replacement, install the pinned store with sample products and an administrator in a separate empty deployment. Set the same test admin in CI, verify offline payments and Ground shipping, remove non-test data and outbound integrations, take a SQL backup with checksum and verify it with RESTORE VERIFYONLY. Update the digest file and run the regression in a clean environment. The bundled backup predates this procedure. See [security guidance](../SECURITY.md).

On a fresh restore, bootstrap applies `docker/seed/disable-mail.sql` before starting the storefront. The script disables the queued mail task and replaces SMTP settings on the disposable copy. It leaves existing databases intact. Run `bash scripts/review-seed.sh` to check a backup offline. Review any failed restore before attempting to reuse the volume.
