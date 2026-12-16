#!/bin/zsh
# Builds the release APK and signs it with the app's permanent key (see new-signing-key.sh).
# Output: release/<app>-v<versionName>.apk plus a .sha256 checksum for the download page.
#
# Key rotation: if the signing folder also holds lineage.bin and signing.properties names a
# legacy key (legacyStoreFile/legacyKeyAlias/legacyStorePassword), the APK is signed with both so
# it still updates installs made with the old key. Not needed for apps that start with this setup.
set -euo pipefail
source "${0:A:h}/common.sh"

prop() { sed -n "s/^$1=//p" "$SIGNING/signing.properties"; }
[[ -f $SIGNING/signing.properties ]] || {
  echo "No signing key for $APP_ID. Run ./scripts/new-signing-key.sh first." >&2; exit 1; }
SDK=$(sdk_dir)
APKSIGNER=$SDK/build-tools/$BUILD_TOOLS_VERSION/apksigner
[[ -x $APKSIGNER ]] || { echo "apksigner not found at $APKSIGNER (check sdk.dir in local.properties)" >&2; exit 1; }

cd "$ROOT"
./gradlew assembleRelease --console=plain -q

NAME=$(sed -n 's/^rootProject.name = "\(.*\)"/\1/p' settings.gradle.kts | tr 'A-Z ' 'a-z-')
OUT=release/$NAME-v$VERSION.apk
mkdir -p release

signer=(--ks "$(prop storeFile)" --ks-key-alias "$(prop keyAlias)" --ks-pass "pass:$(prop storePassword)")
if [[ -f $SIGNING/lineage.bin && -n $(prop legacyStoreFile) ]]; then
  signer=(--ks "$(prop legacyStoreFile)" --ks-key-alias "$(prop legacyKeyAlias)"
    --ks-pass "pass:$(prop legacyStorePassword)" --next-signer $signer
    --lineage "$SIGNING/lineage.bin" --rotation-min-sdk-version 28)
fi
"$APKSIGNER" sign $signer --v4-signing-enabled false --out "$OUT" \
  app/build/outputs/apk/release/app-release-unsigned.apk 2>/dev/null

(cd release && shasum -a 256 "${OUT:t}" > "${OUT:t}.sha256")
"$APKSIGNER" verify --print-certs "$OUT" 2>/dev/null | grep -E 'SHA-256' || true
echo "Built $OUT ($(stat -f %z "$OUT") bytes)"
cat "release/${OUT:t}.sha256"
