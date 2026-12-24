#!/usr/bin/env bash
set -euo pipefail

# Git Bash otherwise rewrites Linux paths passed through `docker exec` into Windows paths.
export MSYS_NO_PATHCONV=1

if [[ -f .env ]]; then
    # Parse only the settings this bootstrap needs; never execute .env as shell code.
    while IFS= read -r line || [[ -n "${line}" ]]; do
        [[ "${line}" =~ ^[[:space:]]*($|#) ]] && continue
        if [[ "${line}" =~ ^[[:space:]]*(DB_USER|DB_PASSWORD|BASE_URL)[[:space:]]*=[[:space:]]*(.*)$ ]]; then
            key="${BASH_REMATCH[1]}"
            value="${BASH_REMATCH[2]%$'\r'}"
            if [[ "${value}" == \"*\" ]]; then
                value="${value:1:${#value}-2}"
            elif [[ "${value}" == \'*\' ]]; then
                value="${value:1:${#value}-2}"
            fi
            if [[ -z "${!key:-}" ]]; then
                export "${key}=${value}"
            fi
        fi
    done < .env
fi

export DB_USER="${DB_USER:-sa}"
: "${DB_PASSWORD:?Set DB_PASSWORD in the environment or root .env file before starting Docker}"
export BASE_URL="${BASE_URL:-http://127.0.0.1:5000}"
case "$BASE_URL" in
    http://127.0.0.1:5000|http://localhost:5000|http://nopcommerce_web) ;;
    *) echo "Bootstrap requires an isolated Docker storefront." >&2; exit 1 ;;
esac

wait_until() {
    local max_seconds="$1"
    local interval="$2"
    shift 2
    local elapsed=0
    until "$@"; do
        if [ "${elapsed}" -ge "${max_seconds}" ]; then
            return 1
        fi
        sleep "${interval}"
        elapsed=$((elapsed + interval))
    done
}

echo "=== [1/5] Starting MSSQL database container ==="
# Never leave a previous storefront connected while replacing its database.
running_image=$(docker inspect -f '{{if .State.Running}}{{.Config.Image}}{{end}}' nopcommerce_web 2>/dev/null || true)
if [[ -n "$running_image" ]] && ! docker compose -f docker/docker-compose.yml config --images | grep -Fxq "$running_image"; then
    echo "Stop the old nopcommerce_web container before switching storefront versions." >&2
    exit 1
fi
if ! docker network inspect docker_qa-network >/dev/null 2>&1; then
    docker network create docker_qa-network >/dev/null
fi
docker compose -f docker/docker-compose.yml up -d nopcommerce_database

echo "=== [2/5] Waiting for nopcommerce_mssql to report healthy ==="
database_healthy() {
    [[ $(docker inspect -f '{{.State.Health.Status}}' nopcommerce_mssql 2>/dev/null) == healthy ]]
}
wait_until 120 2 database_healthy

echo "=== [3/5] Checking and restoring baseline nopCommerce database ==="
# Container healthcheck and restore operations always use the built-in SQL Server 'sa' principal (SA_PASSWORD=${DB_PASSWORD}).
sql() {
    docker exec nopcommerce_mssql sh -c 'SQLCMDPASSWORD="$SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -b -C -S localhost -U sa -d master -h -1 -W -Q "$1"' sh "SET NOCOUNT ON; $1" | tr -d '\r'
}

exists=$(sql "SELECT IIF(DB_ID(N'nopcommerce_db') IS NULL, 0, 1)")
case "$exists" in
    0)
        (cd docker/seed && sha256sum -c nopcommerce_baseline.sha256)
        sql "RESTORE DATABASE [nopcommerce_db] FROM DISK = '/docker-seed/nopcommerce_baseline.bak' WITH MOVE 'nopcommerce_db' TO '/var/opt/mssql/data/nopcommerce_db.mdf', MOVE 'nopcommerce_db_log' TO '/var/opt/mssql/data/nopcommerce_db_log.ldf'"
        sql "USE nopcommerce_db; $(cat docker/seed/disable-mail.sql)"
        sql "USE nopcommerce_db; $(cat docker/seed/checkout.sql)"
        ;;
    1) echo "Checking existing database without replacing it." ;;
    *) echo "Cannot establish database state." >&2; exit 1 ;;
esac
sql "USE nopcommerce_db; IF OBJECT_ID('dbo.Customer') IS NULL OR OBJECT_ID('dbo.OrderItem') IS NULL OR NOT EXISTS (SELECT 1 FROM dbo.UrlRecord WHERE Slug='apple-macbook-pro' AND EntityName='Product' AND IsActive=1) THROW 50001, 'Unexpected QA schema or seed. Existing data preserved.', 1;"
db_id=$(sql "SELECT database_guid FROM sys.database_recovery_status WHERE database_id=DB_ID('nopcommerce_db')")
[[ "$db_id" =~ ^[a-fA-F0-9-]{36}$ ]] || exit 1

echo "=== [4/5] Ensuring nopCommerce App_Data configuration & starting web container ==="
WEB_RUNNING=$(docker inspect -f '{{.State.Running}}' nopcommerce_web 2>/dev/null || echo "false")
if [ "${WEB_RUNNING}" != "true" ]; then
    if [ "$exists" = 0 ]; then
        docker compose -f docker/docker-compose.yml run --rm --no-deps -T --entrypoint sh nopcommerce_web -c \
            'mkdir -p /app/App_Data && cp -f /docker-seed/appsettings.json /app/App_Data/appsettings.json && cp -f /docker-seed/plugins.json /app/App_Data/plugins.json'
    else
        docker compose -f docker/docker-compose.yml run --rm --no-deps -T --entrypoint sh nopcommerce_web -c \
            'mkdir -p /app/App_Data && ([ -f /app/App_Data/appsettings.json ] || cp /docker-seed/appsettings.json /app/App_Data/appsettings.json) && ([ -f /app/App_Data/plugins.json ] || cp /docker-seed/plugins.json /app/App_Data/plugins.json)'
    fi
    docker compose -f docker/docker-compose.yml up -d nopcommerce_web
else
    APP_FILES_OK=$(docker exec nopcommerce_web sh -c '[ -f /app/App_Data/appsettings.json ] && [ -f /app/App_Data/plugins.json ] && echo 1 || echo 0' 2>/dev/null || echo "0")
    if [ "${APP_FILES_OK}" != "1" ] || [ "$exists" = 0 ]; then
        echo "Deploying /app/App_Data/appsettings.json and plugins.json..."
        docker exec nopcommerce_web sh -c 'cp /docker-seed/appsettings.json /app/App_Data/appsettings.json && cp /docker-seed/plugins.json /app/App_Data/plugins.json'
        echo "Restarting nopcommerce_web to apply configuration..."
        docker restart nopcommerce_web >/dev/null
    fi
fi

echo "=== [5/5] Verifying storefront HTTP 200 readiness on ${BASE_URL} ==="
storefront_ready() {
    curl --max-time 15 -fsS "${BASE_URL}/" 2>/dev/null | grep -i "small-searchterms" >/dev/null
}
wait_until 120 3 storefront_ready

echo "$db_id" > .qa-db-id
echo "=== Isolated nopCommerce AUT is fully initialized, healthy, and ready! ==="
