"""Build a self-contained offline analysis ZIP from the repository originals."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile

from decode_300x import decode
from firmware_codec import PROFILES, load_template, repack

ROOT = Path(__file__).resolve().parents[2]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output_directory', type=Path)
    args = parser.parse_args()
    out = args.output_directory.resolve()
    archive = out.with_suffix('.zip')
    if out.exists() or archive.exists():
        parser.error('Output directory or ZIP already exists; choose a new path')
    # Before writing anything, validate all originals and the tracked analysis hashes.
    meta = json.loads((ROOT/'analysis/results/normalized-comparison.json').read_text())['files']
    for region in PROFILES:
        load_template(next((ROOT/'300X'/region).glob('*.bin')))
    out.mkdir(parents=True)
    reports, checks = {}, {}
    for region in PROFILES:
        original = next((ROOT/'300X'/region).glob('*.bin'))
        target = out/region
        target.mkdir()
        shutil.copyfile(original, target/original.name)
        report = decode(target/original.name, target)
        if report['payload_sha256'] != meta[region]['normalized_sha256']:
            raise ValueError(f'{region}: independently archived payload hash differs')
        if not report['linear_thumb_listing_written']:
            shutil.copyfile(ROOT/'analysis/evidence'/region/'disassembly.txt',
                            target/'thumb_disassembly.txt')
            report['listing_source'] = 'existing repository Capstone export'
            (target/'decode_report.json').write_text(json.dumps(report, indent=2)+'\n', encoding='utf-8')
        reports[region] = report
        _, _, raw, payload, _ = load_template(original)
        reconstructed, check = repack(original, payload)
        if reconstructed != raw:
            raise ValueError('Whole-file comparison failed')
        checks[region] = check
    for name in ['firmware_codec.py', 'test_firmware_codec.py', 'decode_300x.py']:
        shutil.copyfile(ROOT/'analysis/scripts'/name, out/name)
    shutil.copyfile(ROOT/'docs/firmware-codec.md', out/'Liesmich.md')
    shutil.copyfile(ROOT/'analysis/results/header-candidates.json', out/'Headerbeobachtungen.json')
    for name, report in [('Gesamtbericht.json', reports), ('Offlinepruefung.json', checks)]:
        (out/name).write_text(json.dumps(report, indent=2)+'\n', encoding='utf-8')
    # Run shipped tests against shipped originals rather than only the checkout.
    result = subprocess.run([sys.executable, str(out/'test_firmware_codec.py')],
                            capture_output=True, text=True)
    (out/'Testprotokoll.txt').write_text(result.stdout+result.stderr, encoding='utf-8')
    if result.returncode:
        raise RuntimeError(result.stdout+result.stderr)
    files = sorted(p for p in out.rglob('*') if p.is_file())
    (out/'SHA256SUMS.txt').write_text(''.join(
        hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.relative_to(out).as_posix()+'\n'
        for p in files), encoding='utf-8')
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
        for path in sorted(out.rglob('*')):
            if path.is_file():
                info = zipfile.ZipInfo(path.relative_to(out).as_posix(), (2026,11,29,0,0,0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o100644 << 16
                z.writestr(info, path.read_bytes())
    with zipfile.ZipFile(archive) as z:
        if z.testzip() is not None:
            raise ValueError('ZIP integrity check failed')
        for line in z.read('SHA256SUMS.txt').decode().splitlines():
            expected, name = line.split('  ', 1)
            if hashlib.sha256(z.read(name)).hexdigest() != expected:
                raise ValueError(f'ZIP content hash differs: {name}')
    print(json.dumps({'archive': str(archive), 'sha256': hashlib.sha256(archive.read_bytes()).hexdigest(),
                      'modified_firmware_included': False, 'device_acceptance_tested': False}, indent=2))


if __name__ == '__main__':
    main()
