#!/bin/sh
# Creates a self-signed certificate for localhost when docker/proxy/certs has none (GES-09, D23).
# Runs on every start of the proxy, before Nginx. To use another certificate (e.g. from mkcert),
# put it in docker/proxy/certs as scea.crt and scea.key: this script then changes nothing.
set -eu

dir=/etc/nginx/certs
crt="$dir/scea.crt"
key="$dir/scea.key"

if [ -s "$crt" ] && [ -s "$key" ]; then
    echo "$0: using the certificate found in $dir"
    exit 0
fi

echo "$0: no certificate in $dir, creating a self-signed one for localhost"
openssl req -x509 -newkey rsa:2048 -nodes -days 365 \
    -keyout "$key" -out "$crt" \
    -subj "/CN=localhost/O=SCEA (local)" \
    -addext "subjectAltName=DNS:localhost,IP:127.0.0.1" 2>/dev/null
chmod 600 "$key"
# The folder is mounted from the host: hand the files to its owner, so they can be removed without root.
chown "$(stat -c '%u:%g' "$dir")" "$crt" "$key"
