#!/bin/bash
# Makes the Android release key, once, and names it in keystore.properties.
#
#   tools/android-key.sh
#
# The key is mytube-release.jks at the root of this repository, where .gitignore
# keeps it (and keystore.properties) out of every commit. The alias and the
# passwords are the ones keystore.properties already holds; none is printed.
#
# It never replaces a key: an app signed with one key cannot be updated by an
# APK signed with another. Keep a copy of both files off this disk.
set -euo pipefail

cd "$(dirname "$0")/.."
source env.sh

properties="$PWD/keystore.properties"
key="$PWD/mytube-release.jks"

value() { sed -n "s/^$1=//p" "$properties" | head -1; }

[ -f "$properties" ] || { echo "No keystore.properties here." >&2; exit 1; }
[ ! -e "$key" ] || { echo "$key is there already; left as it is." >&2; exit 1; }
current="$(value storeFile)"
[ ! -e "$current" ] || { echo "$current is there already; left as it is." >&2; exit 1; }
for secret in "$key" "$properties"; do
  git check-ignore -q "$secret" || { echo "Git would commit $secret." >&2; exit 1; }
done

alias="$(value keyAlias)"
STORE_PASSWORD="$(value storePassword)"
KEY_PASSWORD="$(value keyPassword)"
export STORE_PASSWORD KEY_PASSWORD
[ -n "$alias" ] && [ -n "$STORE_PASSWORD" ] || { echo "keystore.properties lacks an alias or a password." >&2; exit 1; }
[ "$STORE_PASSWORD" = "$KEY_PASSWORD" ] || { echo "The two passwords must be the same (PKCS12)." >&2; exit 1; }

umask 077
keytool -genkeypair -keystore "$key" -storetype PKCS12 -alias "$alias" \
  -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=Mytube" \
  -storepass:env STORE_PASSWORD -keypass:env KEY_PASSWORD

keytool -list -keystore "$key" -alias "$alias" -storepass:env STORE_PASSWORD >/dev/null

sed -i '' "s|^storeFile=.*|storeFile=$key|" "$properties"
echo "Made $key"
echo "Now copy it and keystore.properties somewhere off this disk."
