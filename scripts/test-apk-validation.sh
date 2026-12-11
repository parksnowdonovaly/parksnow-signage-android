#!/bin/sh
set -eu
# Run from the repository root. This touches ONLY the disposable verification package.
: "${JAVA_HOME:?Set JAVA_HOME to the Android Studio JBR}"
: "${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT to the Android SDK directory}"
adb="$ANDROID_SDK_ROOT/platform-tools/adb"
signer="$ANDROID_SDK_ROOT/build-tools/36.0.0/apksigner"
serial=${1:-emulator-5554}
fixture_dir=$(mktemp -d "${TMPDIR:-/tmp}/parksnow-apk-test.XXXXXX")
trap 'rm -rf "$fixture_dir"' EXIT
./gradlew :app:assembleVerification
base_code=$(python3 -c 'import json; print(json.load(open("app/build/outputs/apk/verification/output-metadata.json"))["elements"][0]["versionCode"])')
candidate_code=$((base_code + 1))
./gradlew :app:assembleVerification "-PparksnowVersionCode=$candidate_code" -PparksnowVersionName=1.1-test
cp app/build/outputs/apk/verification/app-verification.apk "$fixture_dir/candidate.apk"
./gradlew :app:assembleDebug :app:assembleVerification :app:assembleVerificationAndroidTest
cp app/build/outputs/apk/debug/app-debug.apk "$fixture_dir/wrong-package.apk"
"$JAVA_HOME/bin/keytool" -genkeypair -keystore "$fixture_dir/test.jks" -storepass test-only-password -keypass test-only-password -alias fixture -dname CN=ParkSnow-Test-Fixture -keyalg RSA -keysize 2048 -validity 2
"$signer" sign --ks "$fixture_dir/test.jks" --ks-pass pass:test-only-password --key-pass pass:test-only-password --out "$fixture_dir/wrong-signer.apk" "$fixture_dir/candidate.apk"
"$adb" -s "$serial" uninstall sk.parksnow.signage.verification >/dev/null 2>&1 || true
"$adb" -s "$serial" install app/build/outputs/apk/verification/app-verification.apk
"$adb" -s "$serial" install -r app/build/outputs/apk/androidTest/verification/app-verification-androidTest.apk
for apk in candidate.apk wrong-package.apk wrong-signer.apk; do
    "$adb" -s "$serial" shell "run-as sk.parksnow.signage.verification sh -c 'cat > cache/$apk'" < "$fixture_dir/$apk"
done
"$adb" -s "$serial" shell am instrument -w -e class sk.parksnow.signage.maintenance.ApkValidationTest sk.parksnow.signage.verification.test/androidx.test.runner.AndroidJUnitRunner > "$fixture_dir/results.txt"
cat "$fixture_dir/results.txt"
# adb can exit successfully even when instrumentation reports a failure.
grep -q '^OK (1 test)' "$fixture_dir/results.txt"
