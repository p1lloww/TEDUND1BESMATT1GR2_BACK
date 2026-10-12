#!/usr/bin/env bash
# Checks the access restrictions of SCEA against the running delivery mode (QUA-02; RNF011, RNF012,
# RNF013; D09, D22, D23, D33). Prints one PASS/FAIL line per check and exits with 1 if any fails.
#
#   docker compose -f docker-compose.yml up -d --build --wait
#   scripts/verify-access.sh
#
# Needs bash, curl and docker. Reads the admin, the database users and the ports from .env.
# Results and known limits: docs/VERIFICACAO_ACESSO.md.

set -u
cd "$(dirname "$0")/.."

COMPOSE=(docker compose -f docker-compose.yml)
# Image the system already uses: gives nc, pg_isready and psql to the throwaway containers below.
TOOLS_IMAGE=postgres:17-alpine
OTHER_ORIGIN=https://evil.example

# Value of a key in .env, or the default when the key is missing or commented out.
env_value() {
    local value
    value=$(grep -E "^$1=" .env 2>/dev/null | tail -n 1 | cut -d= -f2-)
    echo "${value:-${2:-}}"
}

HTTP_PORT=$(env_value HTTP_PORT 80)
HTTPS_PORT=$(env_value HTTPS_PORT 443)
BASE=$(env_value SCEA_PUBLIC_URL https://localhost)
API=$BASE/api
ADMIN_EMAIL=$(env_value SCEA_ADMIN_EMAIL)
ADMIN_PASSWORD=$(env_value SCEA_ADMIN_PASSWORD)
DB_NAME=$(env_value POSTGRES_DB)
DB_SUPERUSER=$(env_value POSTGRES_USER)
DB_APP_USER=$(env_value DB_APP_USER)

passed=0
failed=0

section() { printf '\n%s\n' "$1"; }

# check <description> <expected> <actual>
check() {
    if [ "$2" = "$3" ]; then
        printf '  PASS  %s  [%s]\n' "$1" "$3"
        passed=$((passed + 1))
    else
        printf '  FAIL  %s  [expected: %s | got: %s]\n' "$1" "$2" "$3"
        failed=$((failed + 1))
    fi
}

# "yes" when the command succeeds, "no" otherwise.
answer() { if "$@" >/dev/null 2>&1; then echo yes; else echo no; fi; }

# HTTP status of a request (000 when there is no answer). The certificate is self-signed, hence -k.
status() { curl -sk -o /dev/null -m 10 -w '%{http_code}' "$@"; }

# Value of a response header, empty when it is not there.
header() {
    local name=$1
    shift
    curl -sk -o /dev/null -m 10 -D - "$@" | tr -d '\r' | grep -i "^$name:" | cut -d' ' -f2-
}

host_port_open() { answer timeout 3 bash -c "exec 3<>/dev/tcp/127.0.0.1/$1"; }

container() { "${COMPOSE[@]}" ps -q "$1" 2>/dev/null; }

# Ports a service publishes on the host, as "address:port" (empty when it publishes none).
published() {
    docker inspect "$(container "$1")" --format \
        '{{range $port, $bindings := .NetworkSettings.Ports}}{{range $bindings}}{{.HostIp}}:{{.HostPort}} {{end}}{{end}}' \
        | tr ' ' '\n' | grep -v '^::' | sort -u | xargs
}

networks() {
    docker inspect "$(container "$1")" --format \
        '{{range $name, $network := .NetworkSettings.Networks}}{{$name}} {{end}}' | xargs
}

# Runs a command in a throwaway container attached only to the given network of the system.
from_network() {
    local network=$1
    shift
    docker run --rm --network "scea_$network" "$TOOLS_IMAGE" "$@"
}

in_service() {
    local service=$1
    shift
    "${COMPOSE[@]}" exec -T "$service" "$@"
}

sql() { in_service db psql -U "$DB_SUPERUSER" -d "$DB_NAME" -Atc "$1" 2>/dev/null | xargs; }

echo "SCEA access restrictions (QUA-02)  $(date '+%Y-%m-%d %H:%M %Z')  commit $(git rev-parse --short HEAD 2>/dev/null)"
echo "Target: $BASE"

section "[0] Delivery mode (D22): only docker-compose.yml, without the development override"
for service in proxy backend db mailpit; do
    check "$service is running" yes "$(answer test -n "$(container $service)")"
done
if [ "$failed" -gt 0 ]; then
    printf '\nStart the system first: docker compose -f docker-compose.yml up -d --build --wait\n'
    exit 1
fi
check "db is only on the internal network" "scea_internal" "$(networks db)"
check "backend is only on app, internal and mail" "scea_app scea_internal scea_mail" "$(networks backend)"
check "proxy is only on app and edge" "scea_app scea_edge" "$(networks proxy)"
check "back-end runs with the prod profile" yes \
    "$(answer bash -c "docker inspect $(container backend) --format '{{.Config.Env}}' | grep -q 'SPRING_PROFILES_ACTIVE=prod'")"

section "[1] HTTPS between user, front-end and back-end (RNF013)"
check "http:// page redirects to https://" "301 $BASE/login" \
    "$(curl -s -o /dev/null -m 10 -w '%{http_code} %{redirect_url}' "http://localhost:$HTTP_PORT/login")"
check "http:// API call redirects, never reaches the back-end" "301 $API/institutions" \
    "$(curl -s -o /dev/null -m 10 -w '%{http_code} %{redirect_url}' "http://localhost:$HTTP_PORT/api/institutions")"
check "https:// serves the front-end" 200 "$(status "$BASE/")"
check "TLS 1.3 accepted" 200 "$(status --tlsv1.3 "$BASE/")"
check "TLS 1.2 accepted" 200 "$(status --tlsv1.2 --tls-max 1.2 "$BASE/")"
# Read from the running Nginx: recent curl and OpenSSL refuse TLS 1.1 by themselves, before asking.
check "proxy enables only TLS 1.2 and 1.3" "ssl_protocols TLSv1.2 TLSv1.3;" \
    "$(in_service proxy nginx -T 2>/dev/null | grep ssl_protocols | xargs)"

section "[2] Back-end accepts only the front-end, with a valid token (RNF011)"
token=$(curl -sk -m 10 -H 'Content-Type: application/json' \
    -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}" "$API/auth/login" \
    | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
check "login of the administrator returns a token" yes "$(answer test -n "$token")"
check "without token" 401 "$(status "$API/institutions")"
check "with a forged token" 401 "$(status -H 'Authorization: Bearer forged.token.value' "$API/institutions")"
check "with a valid token" 200 "$(status -H "Authorization: Bearer $token" "$API/institutions")"
check "preflight from another origin" 403 \
    "$(status -X OPTIONS -H "Origin: $OTHER_ORIGIN" -H 'Access-Control-Request-Method: GET' "$API/institutions")"
check "preflight from another origin gets no Access-Control-Allow-Origin" "" \
    "$(header Access-Control-Allow-Origin -X OPTIONS -H "Origin: $OTHER_ORIGIN" \
        -H 'Access-Control-Request-Method: GET' "$API/institutions")"
check "valid token from another origin" 403 \
    "$(status -H "Authorization: Bearer $token" -H "Origin: $OTHER_ORIGIN" "$API/institutions")"
check "preflight from the front-end" 200 \
    "$(status -X OPTIONS -H "Origin: $BASE" -H 'Access-Control-Request-Method: GET' "$API/institutions")"
check "valid token from the front-end" 200 \
    "$(status -H "Authorization: Bearer $token" -H "Origin: $BASE" "$API/institutions")"
check "front-end is the origin allowed by CORS" "$BASE" \
    "$(header Access-Control-Allow-Origin -H "Authorization: Bearer $token" -H "Origin: $BASE" "$API/institutions")"
check "Swagger UI is off" 404 "$(status "$API/swagger-ui.html")"
check "OpenAPI document is off" 404 "$(status "$API/v3/api-docs")"

section "[3] Back-end out of reach, except through the proxy (RNF011, D23)"
check "backend publishes no port" "" "$(published backend)"
check "host port 8080 is closed" no "$(host_port_open 8080)"
check "proxy publishes only the HTTP and HTTPS ports" \
    "$(printf '0.0.0.0:%s\n' "$HTTP_PORT" "$HTTPS_PORT" | sort | xargs)" "$(published proxy)"
check "mailbox is published only on this machine (D33)" "127.0.0.1:$(env_value MAILPIT_UI_PORT 8025)" "$(published mailpit)"
check "proxy reaches backend:8080 (control)" yes "$(answer in_service proxy nc -z -w 3 backend 8080)"
check "container on the edge network reaches backend:8080" no "$(answer from_network edge nc -z -w 3 backend 8080)"

section "[4] Database reached only by the back-end, with a dedicated credential (RNF012)"
check "db publishes no port" "" "$(published db)"
check "host port 5432 is closed" no "$(host_port_open 5432)"
check "back-end network reaches db:5432 (control)" yes "$(answer from_network internal pg_isready -h db -t 3)"
check "proxy reaches db:5432" no "$(answer in_service proxy nc -z -w 3 db 5432)"
check "container on the edge network reaches db:5432" no "$(answer from_network edge pg_isready -h db -t 3)"
check "wrong password is accepted on the back-end network" no \
    "$(answer from_network internal env PGPASSWORD=wrong PGCONNECT_TIMEOUT=3 psql -h db -U "$DB_APP_USER" -d "$DB_NAME" -c 'select 1')"
check "users connected over the network" "$DB_APP_USER" \
    "$(sql "select distinct usename from pg_stat_activity where client_addr is not null and datname = current_database()")"
check "superuser flag of $DB_APP_USER" f "$(sql "select rolsuper from pg_roles where rolname = '$DB_APP_USER'")"
check "create role and create database flags of $DB_APP_USER" "f f" \
    "$(sql "select rolcreaterole, rolcreatedb from pg_roles where rolname = '$DB_APP_USER'" | tr '|' ' ')"

section "[5] Back-end has no way out to the internet (D23, D25)"
check "proxy reaches 1.1.1.1:443 (control: this machine is online)" yes "$(answer in_service proxy nc -z -w 5 1.1.1.1 443)"
check "backend reaches 1.1.1.1:443" no \
    "$(answer in_service backend timeout 5 bash -c 'exec 3<>/dev/tcp/1.1.1.1/443')"

printf '\n%d passed, %d failed\n' "$passed" "$failed"
[ "$failed" -eq 0 ]
