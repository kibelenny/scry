#!/bin/zsh
# Creates this app's permanent release signing key. Run once per app, before the first release.
#
# Every release must be signed with the same key, or Android refuses to install it as an update
# and users must uninstall (losing their data). The key goes outside the repo, in
# ~/.config/<applicationId>-signing/, with a random password in signing.properties.
# Back that folder up somewhere safe.
set -euo pipefail
source "${0:A:h}/common.sh"

if [[ -e $SIGNING/release.jks ]]; then
  echo "A key already exists at $SIGNING/release.jks - refusing to replace it." >&2
  exit 1
fi
KEYTOOL=${JAVA_HOME:+$JAVA_HOME/bin/}keytool
DNAME=${1:-"CN=$APP_ID"}

mkdir -p "$SIGNING" && chmod 700 "$SIGNING"
PW=$(openssl rand -base64 32 | tr -d '/+=' | cut -c1-32)
"$KEYTOOL" -genkeypair -keystore "$SIGNING/release.jks" -storetype PKCS12 -alias release \
  -keyalg RSA -keysize 4096 -validity 36500 -storepass "$PW" -keypass "$PW" -dname "$DNAME" >/dev/null
printf 'storeFile=%s/release.jks\nkeyAlias=release\nstorePassword=%s\nkeyPassword=%s\n' \
  "$SIGNING" "$PW" "$PW" > "$SIGNING/signing.properties"
chmod 600 "$SIGNING"/*

echo "Created $SIGNING/release.jks"
"$KEYTOOL" -list -v -keystore "$SIGNING/release.jks" -storepass "$PW" | grep -m1 'SHA256:'
echo "Back up $SIGNING now. Without it, future releases can't update installed copies."
