"""Check firmware identities, self-hosted descriptors, and local Markdown links."""
import hashlib
import json
from pathlib import Path
import re
import struct
import zipfile
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[2]
CANONICAL = 'https://github.com/mojomedia1812/KQi-300-X-P-Firmware'
# External repositories are cited only as reviewed sources on this evidence page.
# Firmware descriptors and all operational download links remain self-hosted.
REVIEWED_SOURCE_LINKS = {
    'https://github.com/hjcday/KQi-300-X-P-Firmware',
    'https://github.com/jerridev/300X-US',
    'https://github.com/Laufbursche42/niu-update',
}
RESEARCH_ROOT = ROOT / 'research/2026-11-29'


def main():
    manifest = json.loads((ROOT / 'analysis/manifest.json').read_text(encoding='utf-8'))
    assert manifest['repository'] == CANONICAL
    for identity in manifest['firmware_files']:
        region = identity['region']
        source = ROOT / identity['path']
        data = source.read_bytes()
        descriptor = json.loads((ROOT / f'300X/{region}/update.json').read_text(encoding='utf-8'))
        assert len(descriptor['data']['items']) == 1
        item = descriptor['data']['items'][0]
        expected_url = f'{CANONICAL}/raw/refs/heads/main/{identity["path"]}'
        assert item['url'] == identity['url'] == expected_url
        assert item['devicetype'] == 'FOC'
        assert item['version'] == identity['version']
        assert len(data) == int(item['size']) == identity['size']
        assert hashlib.md5(data).hexdigest() == item['md5'] == identity['md5']
        assert hashlib.sha256(data).hexdigest() == identity['sha256']
        assert hashlib.sha1(f'blob {len(data)}\0'.encode()+data).hexdigest() == identity['git_blob_sha1']
        print(f'{region}: original binary, descriptor size, hashes and canonical URL verified')
    package_root = ROOT / '300X/decoded'
    expected, package_name = (package_root/'SHA256SUMS.txt').read_text().strip().split('  ', 1)
    package = package_root/package_name
    assert hashlib.sha256(package.read_bytes()).hexdigest() == expected
    with zipfile.ZipFile(package) as archive:
        assert archive.testzip() is None
        names = archive.namelist()
        assert len(names) == len(set(names)) == 31
        assert all(not n.startswith('/') and '..' not in n.split('/') for n in names)
        inner = archive.read('SHA256SUMS.txt').decode().splitlines()
        assert {line.split('  ', 1)[1] for line in inner} == set(names)-{'SHA256SUMS.txt'}
        for line in inner:
            digest, name = line.split('  ', 1)
            assert hashlib.sha256(archive.read(name)).hexdigest() == digest
        meta = json.loads((ROOT/'analysis/results/normalized-comparison.json').read_text())['files']
        for identity in manifest['firmware_files']:
            region = identity['region']
            name = Path(identity['path']).name
            assert archive.read(f'{region}/{name}') == (ROOT/identity['path']).read_bytes()
            assert hashlib.sha256(archive.read(f'{region}/payload_decoded.analysis.dat')).hexdigest() == meta[region]['normalized_sha256']
        for name in ['firmware_codec.py', 'test_firmware_codec.py', 'decode_300x.py']:
            assert archive.read(name) == (ROOT/'analysis/scripts'/name).read_bytes()
        assert archive.read('Liesmich.md') == (ROOT/'docs/firmware-codec.md').read_bytes()
    print('Complete decoded ZIP: archive hash, all inner hashes, originals, payloads, scripts and guide verified')
    image_root = ROOT / 'docs/assets/niu-patch'
    image_manifest = json.loads((image_root / 'manifest.json').read_text(encoding='utf-8'))
    assert len(image_manifest['annotated_exports']) == 9
    image_files = {
        **{f'screens/{name}': entry for name, entry in image_manifest['screenshots'].items()},
        **image_manifest['annotated_exports'],
    }
    for name, identity in image_files.items():
        data = (image_root / name).read_bytes()
        assert data.startswith(b'\x89PNG\r\n\x1a\n'), name
        assert hashlib.sha256(data).hexdigest() == identity['sha256'], name
        assert list(struct.unpack('>II', data[16:24])) == identity['dimensions'], name
    print('Public screenshot sources and nine annotated PNG exports verified')
    current_root = ROOT / 'docs/assets/niu-patch-5.12.2'
    current = json.loads((current_root / 'manifest.json').read_text(encoding='utf-8'))
    release = json.loads((ROOT / 'apps/niu-patch/release.json').read_text(encoding='utf-8'))
    assert current['app_release'] == release['release_tag']
    assert current['apk_sha256'] == release['sha256']
    assert current['package'] == release['package']
    assert current['scooter_connected'] is False
    assert current['firmware_transfer_started'] is False
    assert current['manual_source_disabled_after_capture'] is True
    assert len(current['screenshots']) == 11
    assert len(current['annotated_exports']) == len(current['figures']) == 12
    for figure in current['figures']:
        assert figure['source'] in current['screenshots']
        assert figure['name'] + '.png' in current['annotated_exports']
        assert (current_root / (figure['name'] + '.svg')).exists()
    current_files = {
        **{f'screens/{name}': entry for name, entry in current['screenshots'].items()},
        **current['annotated_exports'],
    }
    for name, identity in current_files.items():
        data = (current_root / name).read_bytes()
        assert data.startswith(b'\x89PNG\r\n\x1a\n'), name
        assert hashlib.sha256(data).hexdigest() == identity['sha256'], name
        assert list(struct.unpack('>II', data[16:24])) == identity['dimensions'], name
    print('NIU Patch 5.12.2: eleven public sources, twelve annotated PNGs and release identity verified')
    for path in sorted(ROOT.rglob('*.md')):
        if any(part in ('.git', '.venv', 'generated') for part in path.relative_to(ROOT).parts):
            continue
        text = path.read_text(encoding='utf-8')
        assert not re.search(r'[A-Za-z]:[\\/](?:Users|_codex)[\\/]', text), path
        targets = re.findall(r'\[[^\]]+\]\(([^\s)]+)\)', text)
        targets += re.findall(r'\b(?:src|href)="([^"\s]+)"', text)
        for target in targets:
            url = urlsplit(target)
            if url.netloc == 'github.com':
                reviewed_source = (path == ROOT / 'docs/niu-patch-quellen.md'
                                   and target in REVIEWED_SOURCE_LINKS)
                # Research reports cite inspected external repositories. Operational
                # firmware descriptors remain covered by the canonical URL checks above.
                if path.is_relative_to(RESEARCH_ROOT) and (RESEARCH_ROOT/'bootloader/dump-hunt/Repositoryinventar.json').exists():
                    inventory = json.loads((RESEARCH_ROOT/'bootloader/dump-hunt/Repositoryinventar.json').read_text())
                    reviewed_source = any(target == f'https://github.com/{row["repo"]}'
                        or target.startswith(f'https://github.com/{row["repo"]}/')
                        for row in inventory['repositories'])
                assert (target.startswith(CANONICAL + '/') or target == CANONICAL
                        or reviewed_source), (path, target)
            if url.scheme or target.startswith('#'):
                continue
            resolved = (path.parent / unquote(url.path)).resolve()
            assert resolved.is_relative_to(ROOT.resolve()), (path, target)
            assert resolved.exists(), (path, target)
    print('Markdown links verified; operational URLs canonical, external citations limited to reviewed sources')


if __name__ == '__main__':
    main()
