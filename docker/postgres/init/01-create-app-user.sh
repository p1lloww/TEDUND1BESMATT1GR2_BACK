#!/usr/bin/env bash
# Creates the back-end's dedicated database credential (GES-04, RNF012).
# Runs once, as superuser, when the database volume is empty.
# The application user is not a superuser and only owns the "scea" schema.
set -euo pipefail

: "${DB_APP_USER:?set DB_APP_USER in .env}"
: "${DB_APP_PASSWORD:?set DB_APP_PASSWORD in .env}"

# Values are passed as psql variables (:"..." and :'...'), which handle quoting;
# nothing is concatenated into the SQL.
psql -v ON_ERROR_STOP=1 \
     --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
     -v app_user="$DB_APP_USER" -v app_password="$DB_APP_PASSWORD" -v db="$POSTGRES_DB" <<'SQL'
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

-- Application schema, owned by the back-end user (Flyway creates the tables in it).
CREATE SCHEMA scea AUTHORIZATION :"app_user";
ALTER ROLE :"app_user" IN DATABASE :"db" SET search_path = scea;

-- Nobody but the back-end uses the public schema or connects to the database.
REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE :"db" TO :"app_user";
SQL
