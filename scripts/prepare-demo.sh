#!/usr/bin/env bash
# Prepares the presentation (QUA-04, D44): on top of the scenario seed (EST-06, profile "demo"), it
# registers through the API one example account of each profile, the spaces of the collaborator and
# requests waiting to be analysed live. The script of the presentation: docs/ROTEIRO_APRESENTACAO.md.
#
#   SCEA_PROFILES=prod,demo in .env, then:
#   docker compose -f docker-compose.yml down -v                 # starts the database from zero
#   docker compose -f docker-compose.yml up -d --build --wait
#   scripts/prepare-demo.sh
#
# Needs bash, curl and jq. Reads the administrator, the address and the Mailpit port from .env
# (ENV_FILE changes the file). The passwords are defined with the link of the invite, as a professor
# does (D25): the system never receives a password from the administrator. Idempotent: what already
# exists is reused, so it can run again; nothing is duplicated.
#
#   DEMO_PASSWORD  password of the example accounts (default below; 8 to 72 characters, D31)
#   DEMO_DATE      usage date of the example reservations, YYYY-MM-DD (default: tomorrow).
#                  Use the day of the presentation or a later one: it cannot be in the past (RN017).

set -u
export LC_ALL=C
cd "$(dirname "$0")/.."

ENV_FILE=${ENV_FILE:-.env}

# Value of a key in the env file, or the default when the key is missing or commented out.
env_value() {
    local value
    value=$(grep -E "^$1=" "$ENV_FILE" 2>/dev/null | tail -n 1 | cut -d= -f2-)
    echo "${value:-${2:-}}"
}

BASE=$(env_value SCEA_PUBLIC_URL https://localhost)
API=$BASE/api
MAILPIT=http://127.0.0.1:$(env_value MAILPIT_UI_PORT 8025)
ADMIN_EMAIL=$(env_value SCEA_ADMIN_EMAIL)
ADMIN_PASSWORD=$(env_value SCEA_ADMIN_PASSWORD)

DEMO_PASSWORD=${DEMO_PASSWORD:-Demo@2026}
day() { date -d "$1 day" +%F 2>/dev/null || date -v"$1"d +%F; }
DEMO_DATE=${DEMO_DATE:-$(day +1)}

# Seeded by the EST-06 (DemoDataSeeder): the example professors belong to the CCET of the UCSAL.
CCET="Escola de Engenharias e Ciências Tecnológicas (CCET)"

COLLABORATOR_NAME="Ana Paula Ribeiro"
COLLABORATOR_EMAIL="ana.ribeiro@demo.scea.local"
COLLABORATOR_REGISTRATION="UCS-2026-001"
USER_NAME="Bruno Carvalho Santos"
USER_EMAIL="bruno.santos@demo.scea.local"
USER_REGISTRATION="UCS-2026-002"

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

# Sends a request and keeps the HTTP status in STATUS and the body in $TMP/body. The certificate is
# self-signed, hence -k.
#   call <token> <method> <path> [json body]
call() {
    local token=$1 method=$2 path=$3 body=${4:-}
    local args=(-sk -m 30 -o "$TMP/body" -w '%{http_code}' -X "$method")
    [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
    [ -n "$body" ] && args+=(-H 'Content-Type: application/json' -d "$body")
    : > "$TMP/body"
    STATUS=$(curl "${args[@]}" "$API$path")
}

# Field of the last JSON body, empty when it is not there.
value() { jq -r "($1) // empty" "$TMP/body" 2>/dev/null; }

json() { jq -nc "$@"; }

ok() { printf '  ok    %s\n' "$1"; }
skip() { printf '  skip  %s (already there)\n' "$1"; }

# Stops at the first step that fails: the next ones depend on it.
#   expect <description> <expected> <actual>
expect() {
    if [ "$2" = "$3" ]; then
        ok "$1"
    else
        printf '  FAIL  %s  [expected: %s | got: %s]\n' "$1" "$2" "$3"
        [ -s "$TMP/body" ] && printf '        %s\n' "$(head -c 400 "$TMP/body")"
        printf '\nNothing was undone. Fix the cause and run again: what is already there is reused.\n'
        exit 1
    fi
}

# Logs in and keeps the token in TOKEN, empty when the login is refused.
login() {
    call "" POST /auth/login "$(json --arg e "$1" --arg p "$2" '{email: $e, password: $p}')"
    TOKEN=$(value .token)
}

# Token of the newest invite e-mail sent to the address, in the Mailpit inbox (D25, D33).
invite_token() {
    local id attempt
    for attempt in $(seq 1 30); do
        id=$(curl -s -m 5 -G --data-urlencode "query=to:$1" "$MAILPIT/api/v1/search" | jq -r '.messages[0].ID // empty')
        if [ -n "$id" ]; then
            curl -s -m 5 "$MAILPIT/api/v1/message/$id" | jq -r '.Text + .HTML' \
                | grep -o 'token=[A-Za-z0-9._~-]*' | head -n 1 | cut -d= -f2
            return
        fi
        sleep 0.5
    done
}

# Registers the professor, or reuses the one with the same registration number, and leaves the
# account able to log in with DEMO_PASSWORD. Keeps the ids in PROFESSOR and ACCOUNT.
#   professor <registration> <name> <e-mail> <phone>
professor() {
    call "$admin" GET "/professors?registrationNumber=$1&size=100"
    PROFESSOR=$(value "[.content[] | select(.registrationNumber == \"$1\")][0].id")
    if [ -n "$PROFESSOR" ]; then
        call "$admin" GET "/professors/$PROFESSOR"
        ACCOUNT=$(value .accountId)
        skip "professor $2 ($1)"
        login "$3" "$DEMO_PASSWORD"
        expect "$2 logs in with the demonstration password" 200 "$STATUS"
        return
    fi
    call "$admin" POST /professors "$(json --arg c "$center" --arg r "$1" --arg n "$2" --arg e "$3" --arg p "$4" \
        '{centerId: $c, registrationNumber: $r, fullName: $n, email: $e, phone: $p}')"
    expect "registers the professor $2 ($1) in the CCET" 201 "$STATUS"
    PROFESSOR=$(value .professor.id)
    ACCOUNT=$(value .accountId)
    local token
    token=$(invite_token "$3")
    expect "the invite of $2 reached the Mailpit inbox" yes "$([ -n "$token" ] && echo yes || echo no)"
    call "" POST /auth/password "$(json --arg t "$token" --arg p "$DEMO_PASSWORD" '{token: $t, newPassword: $p}')"
    expect "$2 defines the password with the link of the invite (D25)" 204 "$STATUS"
}

# Registers the space in the center of the collaborator, or reuses the one with the same acronym.
# Keeps the id in SPACE.
#   space <acronym> <name> <type> <capacity> <location> <description>
space() {
    call "$collaborator" GET /spaces
    SPACE=$(value "[.. | objects | select(.acronym? == \"$1\")][0].id")
    if [ -n "$SPACE" ]; then
        skip "space $1"
        return
    fi
    call "$collaborator" POST /spaces "$(json --arg a "$1" --arg n "$2" --arg t "$3" --argjson c "$4" --arg l "$5" --arg d "$6" \
        '{acronym: $a, name: $n, type: $t, description: $d, capacity: $c, location: $l}')"
    expect "registers the space $1 ($2)" 201 "$STATUS"
    SPACE=$(value .id)
}

# Registers a software installed in the laboratory, unless one with the same name is there.
#   installed <name> <url> <license> <purpose> <subject>...
installed() {
    local name=$1 url=$2 license=$3 purpose=$4
    shift 4
    call "$collaborator" GET "/spaces/$lab/software"
    if [ -n "$(value "[.[] | select(.name == \"$name\")][0].id")" ]; then
        skip "software $name"
        return
    fi
    call "$collaborator" POST "/spaces/$lab/software" "$(json --arg n "$name" --arg u "$url" --arg l "$license" \
        --arg p "$purpose" '{name: $n, downloadUrl: $u, licenseType: $l, purpose: $p, subjects: $ARGS.positional}' --args "$@")"
    expect "registers the software $name in the laboratory" 201 "$STATUS"
}

reservation() { json --arg s "$1" --arg d "$DEMO_DATE" --arg a "$2" --arg b "$3" '{spaceId: $s, usageDate: $d, startTime: $a, endTime: $b}'; }

echo "SCEA presentation data (QUA-04)  $(date '+%Y-%m-%d %H:%M %Z')"
echo "Target: $BASE  usage date of the reservations: $DEMO_DATE"

printf '\n[0] The system is up, with the seed of the scenario\n'
expect "jq is installed" yes "$(command -v jq >/dev/null && echo yes || echo no)"
expect "the usage date is today or later (RN017)" yes "$([[ ! "$DEMO_DATE" < "$(day +0)" ]] && echo yes || echo no)"
expect "the demonstration password has 8 to 72 characters (D31)" yes \
    "$([ "${#DEMO_PASSWORD}" -ge 8 ] && [ "${#DEMO_PASSWORD}" -le 72 ] && echo yes || echo no)"
expect "front-end answers over HTTPS" 200 "$(curl -sk -o /dev/null -m 10 -w '%{http_code}' "$BASE/")"
expect "Mailpit inbox answers on this machine (D33)" 200 "$(curl -s -o /dev/null -m 10 -w '%{http_code}' "$MAILPIT/api/v1/info")"
login "$ADMIN_EMAIL" "$ADMIN_PASSWORD"
admin=$TOKEN
expect "login of the initial administrator" 200 "$STATUS"
call "$admin" GET '/academic-centers?name=CCET&size=100'
center=$(value "[.content[] | select(.name == \"$CCET\" and .status == \"ACTIVE\")][0].id")
if [ -z "$center" ]; then
    printf '  FAIL  the CCET of the seed is not there\n\n'
    printf 'Start the system with SCEA_PROFILES=prod,demo in %s (the seed of the EST-06) and run again.\n' "$ENV_FILE"
    exit 1
fi
ok "the CCET of the seed is there (EST-06)"

printf '\n[1] Administrator: the example professors and the collaborator profile (RF015, RF019, RF048, D25)\n'
professor "$COLLABORATOR_REGISTRATION" "$COLLABORATOR_NAME" "$COLLABORATOR_EMAIL" 71999990001
collaborator_account=$ACCOUNT
professor "$USER_REGISTRATION" "$USER_NAME" "$USER_EMAIL" 71999990002
login "$COLLABORATOR_EMAIL" "$DEMO_PASSWORD"
if [ "$(value '.roles | index("COLLABORATOR") != null')" = true ]; then
    skip "collaborator profile of $COLLABORATOR_NAME"
else
    call "$admin" PUT "/accounts/$collaborator_account/roles/COLLABORATOR"
    expect "$COLLABORATOR_NAME gets the collaborator profile" 200 "$STATUS"
fi

printf '\n[2] Collaborator: spaces of the CCET (RF025 to RF027, RN012 to RN015)\n'
login "$COLLABORATOR_EMAIL" "$DEMO_PASSWORD"
collaborator=$TOKEN
expect "profiles of $COLLABORATOR_NAME" "COLLABORATOR USER" "$(value '.roles | sort | join(" ")')"

space LAB-INF1 "Laboratório de Informática 1" LABORATORY 30 "Bloco B, sala 201" \
    "Laboratório de programação com 30 computadores."
lab=$SPACE
call "$collaborator" GET /computer-types
computer_type=$(value '[.[] | select(.status == "ACTIVE" and .name == "Desktop")][0].id')
call "$collaborator" PUT "/spaces/$lab/computer-lab" "$(json --arg t "$computer_type" '{computerTypeId: $t}')"
expect "LAB-INF1 is a computer lab with Desktop computers (RN014)" 200 "$STATUS"
installed "Visual Studio Code" "https://code.visualstudio.com/download" FREE \
    "Editor de código para as aulas de programação." "Programação Orientada a Objetos" "Arquitetura de Software"
installed "IntelliJ IDEA Community Edition" "https://www.jetbrains.com/idea/download/" FREE \
    "IDE Java para os projetos com Spring." "Programação Orientada a Objetos" "Arquitetura de Software"
installed "MATLAB" "https://www.mathworks.com/downloads/" PROPRIETARY \
    "Cálculo numérico e simulação." "Cálculo Numérico"

space SALA-101 "Sala 101" ROOM 45 "Bloco A, 1º andar" "Sala de aula com projetor."
room=$SPACE
space AUD-CCET "Auditório do CCET" AUDITORIUM 200 "Bloco C, térreo" "Auditório para palestras e defesas."

printf '\n[3] User: requests to be analysed live (RF039, RF044, RN017, RN019)\n'
login "$USER_EMAIL" "$DEMO_PASSWORD"
user=$TOKEN
expect "profiles of $USER_NAME" USER "$(value '.roles | join(" ")')"
call "$user" GET /my-requests
if [ "$(value 'length')" != 0 ]; then
    skip "requests of $USER_NAME"
else
    call "$user" POST /reservations "$(reservation "$lab" 08:00 10:00)"
    expect "asks for LAB-INF1 from 08:00 to 10:00" 201 "$STATUS"
    approved=$(value .id)
    call "$collaborator" PATCH "/reservations/$approved/approve"
    expect "$COLLABORATOR_NAME approves it: the period is taken" "200 APPROVED" "$STATUS $(value .status)"

    call "$user" POST /reservations "$(reservation "$lab" 09:00 11:00)"
    expect "asks for LAB-INF1 from 09:00 to 11:00, overlapping: stays pending (RN019 live)" "201 PENDING" "$STATUS $(value .status)"
    call "$user" POST /reservations "$(reservation "$room" 19:00 21:00)"
    expect "asks for SALA-101 from 19:00 to 21:00: stays pending (approval live)" "201 PENDING" "$STATUS $(value .status)"

    call "$user" POST /software-requests "$(json --arg l "$lab" '{computerLabId: $l, items: [{softwareName: "PostgreSQL",
        downloadUrl: "https://www.postgresql.org/download/", licenseType: "FREE",
        purpose: "Banco de dados da disciplina de Arquitetura de Software."}]}')"
    expect "asks for PostgreSQL in LAB-INF1: stays pending (approval and installation live)" 201 "$STATUS"
fi

cat <<EOF

Ready for the presentation.

  Profile                Login                          Password
  Administrator          $ADMIN_EMAIL$(printf '%*s' $((31 - ${#ADMIN_EMAIL})) '')(SCEA_ADMIN_PASSWORD in $ENV_FILE)
  Collaborator + User    $COLLABORATOR_EMAIL    $DEMO_PASSWORD
  User                   $USER_EMAIL   $DEMO_PASSWORD

  Front-end: $BASE   Mailpit inbox: $MAILPIT
  Reservations on $DEMO_DATE: LAB-INF1 08:00-10:00 approved; LAB-INF1 09:00-11:00 and SALA-101 19:00-21:00
  pending; PostgreSQL for LAB-INF1 pending. Script: docs/ROTEIRO_APRESENTACAO.md.
EOF
