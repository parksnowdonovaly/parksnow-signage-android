#!/bin/sh
set -eu
# Run from the repository root. Signing secrets are supplied via the environment.
: "${PARKSNOW_KEYSTORE:?Set an absolute path to the existing distribution keystore}"
: "${PARKSNOW_STORE_PASSWORD:?Set the keystore password}"
: "${PARKSNOW_KEY_ALIAS:?Set the signing key alias}"
: "${PARKSNOW_KEY_PASSWORD:?Set the key password}"
code=${1:?Usage: scripts/prepare-release.sh VERSION_CODE VERSION_NAME}
name=${2:?Usage: scripts/prepare-release.sh VERSION_CODE VERSION_NAME}
case "$code" in ''|*[!0-9]*) exit 2;; esac
case "$name" in ''|*[!A-Za-z0-9._-]*) exit 2;; esac
./gradlew :app:assembleRelease "-PparksnowVersionCode=$code" "-PparksnowVersionName=$name"
mkdir -p release-artifacts
cp app/build/outputs/apk/release/app-release.apk "release-artifacts/parksnow-$code.apk"
shasum -a 256 "release-artifacts/parksnow-$code.apk" > "release-artifacts/parksnow-$code.apk.sha256"
