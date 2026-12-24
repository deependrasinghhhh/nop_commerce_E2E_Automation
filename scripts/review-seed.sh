#!/usr/bin/env bash
# Restore only in a disposable container with no network. Never print account or configuration values.
set -euo pipefail
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/../docker/seed"
sha256sum -c nopcommerce_baseline.sha256
export MSSQL_SA_PASSWORD="Qa!$(openssl rand -hex 24)9"
cid=$(docker run --detach --rm --network none --env ACCEPT_EULA=Y --env MSSQL_PID=Developer \
    --env MSSQL_MEMORY_LIMIT_MB=1024 --env MSSQL_SA_PASSWORD \
    mcr.microsoft.com/mssql/server:2022-CU27-ubuntu-22.04)
trap 'docker stop --time 10 "$cid" >/dev/null' EXIT
unset MSSQL_SA_PASSWORD
docker cp nopcommerce_baseline.bak "$cid:/tmp/qa-review.bak"
sql() {
    docker exec -i "$cid" sh -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -b -C -S tcp:127.0.0.1,1433 -U sa -W -l 3'
}
for attempt in {1..24}; do
    if sql <<< 'SELECT 1' >/dev/null 2>&1; then break; fi
    if (( attempt == 24 )); then echo "SQL Server did not become ready" >&2; exit 1; fi
    sleep 2
done
sql <<'SQL'
SET NOCOUNT ON;
RESTORE DATABASE [qa_review] FROM DISK='/tmp/qa-review.bak'
WITH MOVE 'nopcommerce_db' TO '/var/opt/mssql/data/qa_review.mdf',
     MOVE 'nopcommerce_db_log' TO '/var/opt/mssql/data/qa_review_log.ldf';
GO
USE [qa_review];
GO
SELECT 'Customer email outside example domains' AS review_item, COUNT(*) AS records FROM Customer
WHERE NULLIF(Email,'') IS NOT NULL AND Email NOT LIKE '%@example.com'
AND Email NOT LIKE '%@example.net' AND Email NOT LIKE '%@example.org'
UNION ALL SELECT 'Addresses with street or phone', COUNT(*) FROM Address
WHERE NULLIF(Address1,'') IS NOT NULL OR NULLIF(PhoneNumber,'') IS NOT NULL
UNION ALL SELECT 'Stored customer password records', COUNT(*) FROM CustomerPassword
UNION ALL SELECT 'Queued messages', COUNT(*) FROM QueuedEmail
UNION ALL SELECT 'Mail accounts with saved passwords', COUNT(*) FROM EmailAccount WHERE NULLIF(Password,'') IS NOT NULL
UNION ALL SELECT 'Populated sensitive setting names', COUNT(*) FROM Setting WHERE NULLIF(Value,'') IS NOT NULL
AND (Name LIKE '%password%' OR Name LIKE '%secret%' OR Name LIKE '%apikey%' OR Name LIKE '%token%')
UNION ALL SELECT 'External authentication records', COUNT(*) FROM ExternalAuthenticationRecord
UNION ALL SELECT 'Order records', COUNT(*) FROM [Order];
SQL
{ echo 'USE [qa_review];'; cat disable-mail.sql; } | sql
echo "Mail controls verified on the disposable copy."
echo "Counts require human review. They do not establish whether data is synthetic."
