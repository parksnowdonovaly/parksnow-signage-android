#!/usr/bin/env python3
"""Build and verify a release; private credentials never enter the repository."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('version_code', type=int)
parser.add_argument('version_name')
args = parser.parse_args()
if args.version_code < 1 or not re.fullmatch(r'[A-Za-z0-9._-]+', args.version_name):
    parser.error('Invalid version')
root = Path(__file__).resolve().parent.parent
os.chdir(root)
env = os.environ.copy()
keys = ('PARKSNOW_KEYSTORE', 'PARKSNOW_KEY_ALIAS', 'PARKSNOW_STORE_PASSWORD', 'PARKSNOW_KEY_PASSWORD')
if not any(env.get(k) for k in keys):
    config = Path(env.get('PARKSNOW_SIGNING_CONFIG', str(Path.home() / '.android/parksnow-signage/signing.json')))
    if not config.is_file():
        raise SystemExit('Missing private signing configuration; no key is generated automatically.')
    if stat.S_IMODE(config.stat().st_mode) & 0o077:
        raise SystemExit('Signing configuration must be accessible only to its owner (chmod 600).')
    data = json.loads(config.read_text())
    for key, field in zip(keys, ('keystore', 'alias', 'storePassword', 'keyPassword')):
        env[key] = data[field]
if not all(env.get(k) for k in keys):
    raise SystemExit('All four signing environment variables must be supplied together.')
keystore = Path(env['PARKSNOW_KEYSTORE']).expanduser().resolve()
if not keystore.is_file() or root in keystore.parents:
    raise SystemExit('Use an existing private keystore outside this repository.')
env['PARKSNOW_KEYSTORE'] = str(keystore)
env.setdefault('JAVA_HOME', '/Applications/Android Studio.app/Contents/jbr/Contents/Home')
sdk = Path(env.get('ANDROID_SDK_ROOT', str(Path.home() / 'Library/Android/sdk')))
build_tools = sdk / 'build-tools/36.0.0'
# Do not serialize signing credentials into Gradle configuration-cache state.
subprocess.run(['./gradlew', '--no-configuration-cache', '--no-daemon', ':app:assembleRelease',
                f'-PparksnowVersionCode={args.version_code}', f'-PparksnowVersionName={args.version_name}'], env=env, check=True)
# Verification tools do not need signing credentials.
verify_env = {k: v for k, v in env.items() if k not in keys}
metadata = json.loads((root / 'app/build/outputs/apk/release/output-metadata.json').read_text())
if metadata['applicationId'] != 'sk.parksnow.signage' or len(metadata['elements']) != 1:
    raise SystemExit('Unexpected release package or split APK output')
element = metadata['elements'][0]
if element['versionCode'] != args.version_code or element['versionName'] != args.version_name:
    raise SystemExit('Release metadata does not match the requested version')
apk = root / 'app/build/outputs/apk/release' / element['outputFile']
signature = subprocess.check_output([str(build_tools/'apksigner'), 'verify', '--verbose', '--print-certs', str(apk)], env=verify_env, text=True)
subprocess.run([str(build_tools/'apksigner'), 'verify', '--min-sdk-version', '30', '--max-sdk-version', '30', str(apk)], env=verify_env, check=True)
if 'CN=Android Debug' in signature:
    raise SystemExit('Refusing to distribute a debug-signed APK')
expected = (root / 'scripts/release-certificate.sha256').read_text().strip()
actual = re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)', signature)
if not actual or actual.group(1) != expected or 'Number of signers: 1' not in signature:
    raise SystemExit('Signing certificate differs from the permanent distribution certificate')
badging = subprocess.check_output([str(build_tools/'aapt'), 'dump', 'badging', str(apk)], text=True)
if 'application-debuggable' in badging or "'arm64-v8a'" not in badging:
    raise SystemExit('Release must be non-debuggable and include ARM64')
min_sdk = re.search(r"sdkVersion:'(\d+)'", badging)
if not min_sdk or int(min_sdk.group(1)) > 30:
    raise SystemExit('Release is not installable on Android 11')
out = root / 'release-artifacts' / args.version_name
out.mkdir(parents=True, exist_ok=True)
target = out / f'parksnow-{args.version_code}.apk'
# Never silently replace an already exported release with different bytes.
digest = hashlib.file_digest(apk.open('rb'), 'sha256').hexdigest() if hasattr(hashlib, 'file_digest') else hashlib.sha256(apk.read_bytes()).hexdigest()
if target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() != digest:
    raise SystemExit('Different APK already exists for this release. Use a new version.')
shutil.copy2(apk, target)
(out / (target.name + '.sha256')).write_text(f'{digest}  {target.name}\n')
(out / 'signature.txt').write_text(signature)
print(signature)
print(f'Verified release: {target}\nSHA-256: {digest}')
