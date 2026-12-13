#!/usr/bin/env python3
"""Verify a locally signed APK and upload a GitHub draft; publish only with --publish."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess

ROOT = Path(__file__).resolve().parent.parent


def digest(path):
    checksum = hashlib.sha256()
    with path.open('rb') as source:
        for chunk in iter(lambda: source.read(65536), b''):
            checksum.update(chunk)
    return checksum.hexdigest()


def run(command, **kwargs):
    return subprocess.check_output(command, text=True, **kwargs).strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repository', help='GitHub owner/repository')
    parser.add_argument('version_code', type=int)
    parser.add_argument('version_name')
    parser.add_argument('--beta', action='store_true')
    parser.add_argument('--publish', action='store_true', help='Publish after verifying every uploaded asset')
    parser.add_argument('--check-only', action='store_true', help='Local verification only, without GitHub access')
    args = parser.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9_.-]+', args.repository):
        parser.error('Expected owner/repository')
    if not 1 <= args.version_code <= 999999999 or not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9.-]+)?', args.version_name):
        parser.error('Invalid version')
    if args.check_only and args.publish:
        parser.error('--check-only cannot publish')
    if '-' in args.version_name and not args.beta:
        parser.error('Prerelease versions require --beta')
    directory = ROOT / 'release-artifacts' / args.version_name
    apk = directory / f'parksnow-{args.version_code}.apk'
    checksum = apk.with_suffix('.apk.sha256')
    notes = ROOT / 'docs/releases' / f'{args.version_name}.md'
    if not all(p.is_file() for p in (apk, checksum, notes)):
        raise SystemExit('Missing APK, checksum or release notes; run prepare-release.sh first.')
    sha = digest(apk)
    if checksum.read_text().strip() != f'{sha}  {apk.name}':
        raise SystemExit('APK checksum mismatch; refusing upload.')
    env = os.environ.copy()
    env.setdefault('JAVA_HOME', '/Applications/Android Studio.app/Contents/jbr/Contents/Home')
    sdk = Path(env.get('ANDROID_SDK_ROOT', str(Path.home() / 'Library/Android/sdk')))
    build_tools = sdk / 'build-tools/36.0.0'
    signature = run([str(build_tools/'apksigner'), 'verify', '--verbose', '--print-certs', str(apk)], env=env)
    run([str(build_tools/'apksigner'), 'verify', '--min-sdk-version', '30', '--max-sdk-version', '30', str(apk)], env=env)
    cert = re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)', signature)
    if not cert or cert.group(1) != (ROOT/'scripts/release-certificate.sha256').read_text().strip() or 'Number of signers: 1' not in signature:
        raise SystemExit('APK is not signed with the permanent ParkSnow key.')
    badging = run([str(build_tools/'aapt'), 'dump', 'badging', str(apk)])
    package = re.search(r"package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", badging)
    minimum = re.search(r"sdkVersion:'(\d+)'", badging)
    if not package or package.groups() != ('sk.parksnow.signage', str(args.version_code), args.version_name):
        raise SystemExit('APK package or version differs from the requested release.')
    if 'application-debuggable' in badging or "'arm64-v8a'" not in badging or not minimum or int(minimum.group(1)) > 30:
        raise SystemExit('APK must be a non-debuggable ARM64 release supporting Android 11.')
    if not 0 < apk.stat().st_size <= 300 * 1024 * 1024:
        raise SystemExit('APK exceeds updater size limits.')
    print(f'Verified {apk.name}; SHA-256 {sha}')
    if args.check_only:
        return
    gh = shutil.which('gh') or '/opt/homebrew/bin/gh'
    def api(path):
        return json.loads(run([gh, 'api', '--hostname', 'github.com', path]))
    repo = api(f'repos/{args.repository}')
    if repo.get('private') or not repo.get('permissions', {}).get('push'):
        raise SystemExit('A public repository with push access is required.')
    tag = f'v{args.version_name}'
    # Never create a tag against an arbitrary/default commit or replace a published release.
    api(f'repos/{args.repository}/git/ref/tags/{tag}')
    def find_release():
        pages = json.loads(run([gh, 'api', '--hostname', 'github.com', '--paginate', '--slurp', f'repos/{args.repository}/releases?per_page=100']))
        return next((release for page in pages for release in page if release['tag_name'] == tag), None)
    existing = find_release()
    if existing is not None and not existing['draft']:
        raise SystemExit('Release is already published; use a new version instead of replacing it.')
    if existing is None:
        command = [gh, 'release', 'create', tag, '--repo', args.repository, '--verify-tag', '--draft',
                   '--title', f'ParkSnow Signage {args.version_name}', '--notes-file', str(notes)]
        if args.beta:
            command.append('--prerelease')
        run(command)
    # The by-tag endpoint does not expose drafts; authenticated listing provides the ID.
    release = find_release()
    if release is None or not release['draft']:
        raise SystemExit('Expected an unpublished draft release.')
    release_id = release['id']
    if bool(release['prerelease']) != args.beta or release.get('body', '').replace('\r\n', '\n').strip() != notes.read_text().strip():
        raise SystemExit('Existing draft channel/notes differ. Review the draft before retrying.')
    # Only these two explicitly selected files leave the Mac; no keystore or private configuration.
    for path in (apk, checksum):
        remote = next((asset for asset in release['assets'] if asset['name'] == path.name), None)
        if remote is not None:
            if remote.get('digest') != f'sha256:{digest(path)}' or remote['size'] != path.stat().st_size:
                raise SystemExit('Draft contains a different asset; refusing to overwrite it.')
        else:
            run([gh, 'release', 'upload', tag, str(path), '--repo', args.repository])
    release = api(f'repos/{args.repository}/releases/{release_id}')
    if {a['name'] for a in release['assets']} != {apk.name, checksum.name}:
        raise SystemExit('Unexpected draft assets; review before publishing.')
    for path in (apk, checksum):
        remote = next(a for a in release['assets'] if a['name'] == path.name)
        if remote.get('state') != 'uploaded' or remote.get('digest') != f'sha256:{digest(path)}' or remote['size'] != path.stat().st_size:
            raise SystemExit('GitHub asset digest or size mismatch; draft was not published.')
    if args.publish:
        run([gh, 'release', 'edit', tag, '--repo', args.repository, '--draft=false', '--latest=false' if args.beta else '--latest'])
        release = api(f'repos/{args.repository}/releases/{release_id}')
        if release['draft']:
            raise SystemExit('Release publication was not confirmed.')
    print(('Published: ' if args.publish else 'Verified draft: ') + release['html_url'])


if __name__ == '__main__':
    main()
