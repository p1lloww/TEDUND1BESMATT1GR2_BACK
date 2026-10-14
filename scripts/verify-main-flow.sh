#!/usr/bin/env bash
# Runs the main flow of SCEA end to end against the running delivery mode, with the three profiles
# (administrator, collaborator and user), and measures the response times (QUA-01; RNF024, D42).
# Prints one PASS/FAIL line per check and exits with 1 if any fails.
#
#   docker compose -f docker-compose.yml up -d --build --wait
#   scripts/verify-main-flow.sh
#
# Needs bash, curl and jq. Reads the administrator, the address and the Mailpit port from .env.
# It registers its own data (names with "QUA-01" and the time of the run) and deactivates it at the
# end: the system has no deletion (D07). Results and known limits: docs/TESTE_PONTA_A_PONTA.md.

set -u
export LC_ALL=C
cd "$(dirname "$0")/.."

# RNF024: 95% of the queries and registrations answer within 3 seconds.
LIMIT_MS=3000
# Samples of each query and of the registration that is repeated (D42).
QUERY_SAMPLES=${QUERY_SAMPLES:-30}
WRITE_SAMPLES=${WRITE_SAMPLES:-10}

# Value of a key in .env, or the default when the key is missing or commented out.
env_value() {
    local value
    value=$(grep -E "^$1=" .env 2>/dev/null | tail -n 1 | cut -d= -f2-)
    echo "${value:-${2:-}}"
}

BASE=$(env_value SCEA_PUBLIC_URL https://localhost)
API=$BASE/api
MAILPIT=http://127.0.0.1:$(env_value MAILPIT_UI_PORT 8025)
ADMIN_EMAIL=$(env_value SCEA_ADMIN_EMAIL)
ADMIN_PASSWORD=$(env_value SCEA_ADMIN_PASSWORD)

TAG=$(date +%m%d%H%M%S)
# Password of the two professors of this run, random and thrown away with them at the end.
PASSWORD=$(od -An -N12 -tx1 /dev/urandom | tr -d ' \n')
COLLABORATOR_EMAIL="qua01.colaborador.$TAG@demo.scea.local"
USER_EMAIL="qua01.usuario.$TAG@demo.scea.local"
day() { date -d "$1 day" +%F 2>/dev/null || date -v"$1"d +%F; }
USAGE_DATE=$(day +1)
# The reports filter by the date of the request, which is the date of the server (D40).
REPORT_RANGE="from=$(day -1)&to=$(day +2)"

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
: > "$TMP/times"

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

# Sends a request and keeps the HTTP status in STATUS and the body in $TMP/body. The time goes to
# $TMP/times under <kind>: "query", "write" or "other" (login and the checks that expect a refusal).
# The certificate is self-signed, hence -k.
#   call <kind> <token> <method> <path> [json body]
call() {
    local kind=$1 token=$2 method=$3 path=$4 body=${5:-} seconds label
    local args=(-sk -m 30 -o "$TMP/body" -w '%{http_code} %{time_total}' -X "$method")
    [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
    [ -n "$body" ] && args+=(-H 'Content-Type: application/json' -d "$body")
    : > "$TMP/body"
    read -r STATUS seconds < <(curl "${args[@]}" "$API$path")
    label=$(echo "$method $path" | sed -E 's/[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/{id}/g; s/\?.*//')
    printf '%s\t%s\t%s\n' "$kind" "$label" "${seconds:-0}" >> "$TMP/times"
}

# Field of the last JSON body, empty when it is not there.
value() { jq -r "($1) // empty" "$TMP/body" 2>/dev/null; }

json() { jq -nc "$@"; }

# Logs in and keeps the token in TOKEN, empty when the login is refused.
login() {
    call other "" POST /auth/login "$(json --arg e "$1" --arg p "$2" '{email: $e, password: $p}')"
    TOKEN=$(value .token)
}

# Token of the invite e-mail in the Mailpit inbox (D25, D33); the e-mail is sent after the answer.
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

# Repeats a query and counts the answers that are not 200.
#   sample <description> <token> <path>
sample() {
    local wrong=0 i
    for i in $(seq 1 "$QUERY_SAMPLES"); do
        call query "$2" GET "$3"
        [ "$STATUS" = 200 ] || wrong=$((wrong + 1))
    done
    check "$1: answers other than 200 in $QUERY_SAMPLES" 0 "$wrong"
}

# "n median p95 max" of a kind of request ("" for all of them), the times in milliseconds.
summary() {
    awk -F'\t' -v kind="$1" 'kind == "" || $1 == kind { print $3 }' "$TMP/times" | sort -n | awk '
        { v[NR] = $1 }
        END {
            if (NR == 0) { print "0 0 0 0"; exit }
            high = int(NR * 0.95); if (high < NR * 0.95) high++
            printf "%d %d %d %d\n", NR, v[int((NR + 1) / 2)] * 1000 + 0.5, v[high] * 1000 + 0.5, v[NR] * 1000 + 0.5
        }'
}

# check_limit <description> <milliseconds>
check_limit() {
    if [ "$2" -le "$LIMIT_MS" ]; then
        printf '  PASS  %s  [%s ms]\n' "$1" "$2"
        passed=$((passed + 1))
    else
        printf '  FAIL  %s  [limit: %s ms | got: %s ms]\n' "$1" "$LIMIT_MS" "$2"
        failed=$((failed + 1))
    fi
}

echo "SCEA main flow (QUA-01)  $(date '+%Y-%m-%d %H:%M %Z')  commit $(git rev-parse --short HEAD 2>/dev/null)"
echo "Target: $BASE  run: $TAG"

section "[0] The system is up"
check "jq is installed" yes "$(command -v jq >/dev/null && echo yes || echo no)"
check "front-end answers over HTTPS" 200 "$(curl -sk -o /dev/null -m 10 -w '%{http_code}' "$BASE/")"
check "Mailpit inbox answers on this machine (D33)" 200 "$(curl -s -o /dev/null -m 10 -w '%{http_code}' "$MAILPIT/api/v1/info")"
login "$ADMIN_EMAIL" "$ADMIN_PASSWORD"
admin=$TOKEN
check "login of the initial administrator" 200 "$STATUS"
check "profiles of the administrator" ADMIN "$(value '.roles | join(" ")')"
if [ "$failed" -gt 0 ]; then
    printf '\nStart the system first: docker compose -f docker-compose.yml up -d --build --wait\n'
    exit 1
fi

section "[1] Administrator: academic structure, professors and profiles (RF004 to RF019, D25)"
call query "$admin" GET '/shifts?status=ACTIVE'
shift_id=$(value '.[0].id')
if [ -z "$shift_id" ]; then
    call write "$admin" POST /shifts "$(json --arg n "Turno QUA-01 $TAG" '{name: $n}')"
    shift_id=$(value .id)
fi
check "there is an active shift for the course" yes "$([ -n "$shift_id" ] && echo yes || echo no)"

call write "$admin" POST /institutions "$(json --arg a "Q$TAG" --arg n "IES do roteiro QUA-01 $TAG" \
    --arg e "ies.$TAG@demo.scea.local" --arg p "7133${TAG: -6}" \
    '{acronym: $a, name: $n, centralEmail: $e, centralPhone: $p}')"
check "registers the institution" 201 "$STATUS"
institution=$(value .id)

call write "$admin" POST /academic-centers "$(json --arg i "$institution" --arg n "Centro do roteiro QUA-01 $TAG" \
    --arg e "ca.$TAG@demo.scea.local" --arg p "7134${TAG: -6}" \
    '{institutionId: $i, name: $n, centralEmail: $e, centralPhone: $p}')"
check "registers the academic center in the institution" 201 "$STATUS"
center=$(value .id)

call write "$admin" POST /courses "$(json --arg c "$center" --arg a "C$TAG" --arg d "Curso do roteiro QUA-01 $TAG" \
    --arg s "$shift_id" '{centerId: $c, acronym: $a, description: $d, shiftIds: [$s]}')"
check "registers the course in the center" 201 "$STATUS"
course=$(value .id)

call write "$admin" POST /professors "$(json --arg c "$center" --arg r "QC$TAG" --arg n "Colaborador do roteiro QUA-01 $TAG" \
    --arg e "$COLLABORATOR_EMAIL" --arg p "719${TAG: -8}" \
    '{centerId: $c, registrationNumber: $r, fullName: $n, email: $e, phone: $p}')"
check "registers the professor who will be the collaborator" 201 "$STATUS"
collaborator_professor=$(value .professor.id)
collaborator_account=$(value .accountId)

call write "$admin" POST /professors "$(json --arg c "$center" --arg r "QU$TAG" --arg n "Usuário do roteiro QUA-01 $TAG" \
    --arg e "$USER_EMAIL" --arg p "718${TAG: -8}" \
    '{centerId: $c, registrationNumber: $r, fullName: $n, email: $e, phone: $p}')"
check "registers the professor who will be the user" 201 "$STATUS"
user_professor=$(value .professor.id)

login "$USER_EMAIL" "$PASSWORD"
check "account without a password does not log in" 401 "$STATUS"

for email in "$COLLABORATOR_EMAIL" "$USER_EMAIL"; do
    token=$(invite_token "$email")
    check "invite of ${email%%.[0-9]*} reached the inbox" yes "$([ -n "$token" ] && echo yes || echo no)"
    call write "" POST /auth/password "$(json --arg t "$token" --arg p "$PASSWORD" '{token: $t, newPassword: $p}')"
    check "the professor defines the password with the link of the invite" 204 "$STATUS"
done

call write "$admin" PUT "/accounts/$collaborator_account/roles/COLLABORATOR"
check "administrator grants the collaborator profile" 200 "$STATUS"

section "[2] Collaborator: space of the own academic center (RF023 to RF026, RN012, RN013, RN015)"
login "$COLLABORATOR_EMAIL" "$PASSWORD"
collaborator=$TOKEN
check "profiles of the collaborator" "COLLABORATOR USER" "$(value '.roles | sort | join(" ")')"

call query "$collaborator" GET /computer-types
computer_type=$(value '[.[] | select(.status == "ACTIVE")][0].id')
if [ -z "$computer_type" ]; then
    call write "$admin" POST /computer-types "$(json --arg n "Desktop QUA-01 $TAG" '{name: $n}')"
    computer_type=$(value .id)
fi

call write "$collaborator" POST /spaces "$(json --arg a "L$TAG" --arg n "Laboratório do roteiro QUA-01 $TAG" \
    '{acronym: $a, name: $n, type: "LABORATORY", description: "Criado pelo roteiro do QUA-01.", capacity: 30, location: "Bloco do roteiro"}')"
check "registers the laboratory" 201 "$STATUS"
space=$(value .id)
check "the space is born active (RN012)" ACTIVE "$(value .status)"
check "the space belongs to the center of the collaborator (RN013, RN015)" "$center" "$(value .academicCenterId)"

call write "$collaborator" PUT "/spaces/$space/computer-lab" "$(json --arg t "$computer_type" '{computerTypeId: $t}')"
check "marks it as a computer lab (RN014)" 200 "$STATUS"

call query "$collaborator" GET /spaces
check "the list of the collaborator shows the new space" 1 "$(value "[.. | objects | select(.id? == \"$space\")] | length")"

section "[3] User: looks up the spaces and asks for the reservation (RF027, RF028, RN016, RN017)"
login "$USER_EMAIL" "$PASSWORD"
user=$TOKEN
check "profiles of the user" USER "$(value '.roles | join(" ")')"

call query "$user" GET /spaces/catalog
check "the catalog shows the laboratory, with no reserved period" 0 \
    "$(value "[.[] | select(.id == \"$space\")][0].reservedPeriods | length")"

reservation() { json --arg s "$space" --arg d "$1" --arg a "$2" --arg b "$3" '{spaceId: $s, usageDate: $d, startTime: $a, endTime: $b}'; }

call write "$user" POST /reservations "$(reservation "$USAGE_DATE" 08:00 10:00)"
check "asks for the laboratory from 08:00 to 10:00" "201 PENDING" "$STATUS $(value .status)"
first=$(value .id)

call write "$user" POST /reservations "$(reservation "$USAGE_DATE" 09:00 11:00)"
check "asks for an overlapping period, accepted while pending" "201 PENDING" "$STATUS $(value .status)"
second=$(value .id)

call other "$user" POST /reservations "$(reservation "$USAGE_DATE" 10:00 09:00)"
check "end before the start is refused (RN017)" 422 "$STATUS"
call other "$user" POST /reservations "$(reservation "$(day -2)" 08:00 10:00)"
check "usage date in the past is refused (RN017)" 422 "$STATUS"

call query "$user" GET /my-requests
check "\"my requests\" shows the two pending reservations" 2 \
    "$(value "[.[] | select(.spaceId == \"$space\" and .status == \"PENDING\")] | length")"

section "[4] Collaborator: analyses the reservations (RF030 to RF032, RN019, RN021, D36)"
call query "$collaborator" GET '/reservations/pending?size=100'
check "the pending list of the center shows the two reservations" 2 \
    "$(value "[.content[] | select(.spaceId == \"$space\")] | length")"

call write "$collaborator" PATCH "/reservations/$first/approve"
check "approves the first reservation" "200 APPROVED" "$STATUS $(value .status)"

call other "$collaborator" PATCH "/reservations/$second/approve"
check "approving the overlapping one is refused (RN019)" 409 "$STATUS"

call other "$collaborator" PATCH "/reservations/$second/reject" '{"justification": ""}'
check "rejecting without a justification is refused (RN021)" 400 "$STATUS"

call write "$collaborator" PATCH "/reservations/$second/reject" '{"justification": "Horário já reservado (roteiro do QUA-01)."}'
check "rejects it with a justification" "200 REJECTED" "$STATUS $(value .status)"

section "[5] User: period unavailable, then released (RF029, RF043, RN020, RN023, RN024)"
availability="/reservations/availability?spaceId=$space&date=$USAGE_DATE&startTime=08:30&endTime=09:30"
call query "$user" GET "$availability"
check "the approved period is unavailable (RN020)" false "$(jq -r .available "$TMP/body" 2>/dev/null)"

call query "$user" GET /spaces/catalog
check "the catalog shows the reserved period" "08:00 10:00" \
    "$(value "[.[] | select(.id == \"$space\")][0].reservedPeriods[0] | .startTime + \" \" + .endTime")"

call other "$collaborator" PATCH "/reservations/$first/release"
check "someone who is not the author cannot confirm the release (RN023)" 422 "$STATUS"

call write "$user" PATCH "/reservations/$first/release"
check "the author confirms the release" "200 FINISHED" "$STATUS $(value .status)"

call query "$user" GET "$availability"
check "the period is available again (RN020)" true "$(jq -r .available "$TMP/body" 2>/dev/null)"

call query "$user" GET /my-requests
check "\"my requests\" ends with one finished and one rejected" "FINISHED REJECTED" \
    "$(value "[.[] | select(.spaceId == \"$space\") | .status] | sort | join(\" \")")"
check "the user sees the justification of the rejection" "Horário já reservado (roteiro do QUA-01)." \
    "$(value "[.[] | select(.id == \"$second\")][0].justification")"

section "[6] Each profile only reaches its own functions (RF003, RNF022)"
call other "$user" GET /institutions
check "user on the academic structure" 403 "$STATUS"
call other "$user" GET /spaces
check "user on the maintenance of spaces" 403 "$STATUS"
call other "$user" PATCH "/reservations/$second/approve"
check "user approving a reservation" 403 "$STATUS"
call other "$collaborator" GET /institutions
check "collaborator on the academic structure" 403 "$STATUS"
call other "$collaborator" GET /audit-logs
check "collaborator on the audit log" 403 "$STATUS"
call other "$admin" GET /spaces
check "administrator on the maintenance of spaces" 403 "$STATUS"
call other "$admin" POST /reservations "$(reservation "$USAGE_DATE" 14:00 15:00)"
check "administrator asking for a reservation" 403 "$STATUS"

call query "$admin" GET "/audit-logs?entityId=$first"
check "the audit log has the request, the approval and the release of the reservation (RF021)" 3 "$(value .totalElements)"

section "[7] Response times: $QUERY_SAMPLES samples of each query, $WRITE_SAMPLES of the reservation (RNF024, D42)"
wrong=0
for i in $(seq 1 "$WRITE_SAMPLES"); do
    call write "$user" POST /reservations "$(reservation "$USAGE_DATE" 14:00 15:00)"
    [ "$STATUS" = 201 ] || wrong=$((wrong + 1))
    call write "$user" PATCH "/reservations/$(value .id)/cancel"
    [ "$STATUS" = 200 ] || wrong=$((wrong + 1))
done
check "user asks for and cancels a reservation: wrong answers in $((WRITE_SAMPLES * 2))" 0 "$wrong"

sample "administrator, institutions" "$admin" /institutions
sample "administrator, one institution" "$admin" "/institutions/$institution"
sample "administrator, academic centers" "$admin" /academic-centers
sample "administrator, courses" "$admin" /courses
sample "administrator, professors" "$admin" /professors
sample "administrator, audit log" "$admin" /audit-logs
sample "administrator, structure report" "$admin" /academic-reports/structure
sample "administrator, structure report in PDF" "$admin" /academic-reports/structure.pdf
sample "administrator, professors report" "$admin" /academic-reports/professors
sample "administrator, professors report in PDF" "$admin" /academic-reports/professors.pdf
sample "collaborator, spaces" "$collaborator" /spaces
sample "collaborator, one space" "$collaborator" "/spaces/$space"
sample "collaborator, pending reservations" "$collaborator" /reservations/pending
sample "collaborator, pending software requests" "$collaborator" /software-requests/pending
sample "collaborator, report" "$collaborator" "/request-reports/collaborator?$REPORT_RANGE"
sample "collaborator, report in PDF" "$collaborator" "/request-reports/collaborator.pdf?$REPORT_RANGE"
sample "user, catalog of spaces" "$user" /spaces/catalog
sample "user, availability" "$user" "$availability"
sample "user, my requests" "$user" /my-requests
sample "user, report" "$user" "/request-reports/user?$REPORT_RANGE"
sample "user, report in PDF" "$user" "/request-reports/user.pdf?$REPORT_RANGE"

section "[8] Cleanup: deactivates what this run registered (D07, D28)"
call write "$collaborator" PATCH "/spaces/$space/deactivate" '{"reason": "Fim do roteiro do QUA-01", "confirmed": true}'
check "collaborator deactivates the laboratory" "200 true" "$STATUS $(value .deactivated)"
for professor in "$collaborator_professor" "$user_professor"; do
    call write "$admin" PATCH "/professors/$professor/deactivate" '{"reason": "Fim do roteiro do QUA-01"}'
    check "administrator deactivates the professor, with the reason (RN009)" 200 "$STATUS"
done
call write "$admin" PATCH "/courses/$course/deactivate"
check "administrator deactivates the course" 200 "$STATUS"
call write "$admin" PATCH "/academic-centers/$center/deactivate"
check "administrator deactivates the academic center" 200 "$STATUS"
call write "$admin" PATCH "/institutions/$institution/deactivate"
check "administrator deactivates the institution" 200 "$STATUS"
login "$USER_EMAIL" "$PASSWORD"
check "the deactivated professor no longer logs in" 401 "$STATUS"

section "[9] Limit of $LIMIT_MS ms in 95% of the requests (RNF024)"
printf '  %-6s %-46s %4s %8s %8s %8s\n' kind request n median p95 max
sort -t "$(printf '\t')" -k1,1 -k2,2 -k3,3n "$TMP/times" | awk -F'\t' '
    function report(    middle, high) {
        if (n == 0) return
        middle = int((n + 1) / 2)
        high = int(n * 0.95); if (high < n * 0.95) high++
        printf "  %-6s %-46s %4d %5d ms %5d ms %5d ms\n", kind, label, n, v[middle] * 1000 + 0.5, v[high] * 1000 + 0.5, v[n] * 1000 + 0.5
    }
    $1 != kind || $2 != label { report(); kind = $1; label = $2; n = 0 }
    { v[++n] = $3 }
    END { report() }'
echo
GROUPS_OF_REQUESTS=("query:queries" "write:registrations and changes" ":every request of this run")
for group in "${GROUPS_OF_REQUESTS[@]}"; do
    read -r count median high slowest < <(summary "${group%%:*}")
    printf '  %-53s %4d %5d ms %5d ms %5d ms\n' "${group#*:}" "$count" "$median" "$high" "$slowest"
done
echo
for group in "${GROUPS_OF_REQUESTS[@]}"; do
    read -r count median high slowest < <(summary "${group%%:*}")
    check_limit "${group#*:}: 95th percentile of $count requests" "$high"
done
check_limit "slowest request of this run" "$slowest"

printf '\n%d passed, %d failed\n' "$passed" "$failed"
[ "$failed" -eq 0 ]
