"""Offline codec for three identified KQi 300X FOC packages. No device access.

Same-length modified payloads can be repacked, including the observed header
word sum. Device acceptance is NOT established by this offline operation.
"""
import argparse
import hashlib
import json
from pathlib import Path
import struct

START = 0x400
PROFILES = {
    'DE': dict(sha256='48533095b473f9ba6ce4e64d9be3ae994ec9f7bc2861b98427f272ade94a525c',
               key=0x2fc23, length=28292, checksum_offset=0x28, key_offset=0x6b, length_offset=0x8e),
    'EU': dict(sha256='9e91ea7dab2050556fcdb967e5573e8b932d9ef2be30d9b55b3aa9cb0de2ad1e',
               key=0x7154a, length=28560, checksum_offset=0x44, key_offset=0x6d, length_offset=0x9c),
    'US': dict(sha256='fbc1390c7f0befbd4e66958a36454cec045d4a0e0517e8dca006b6cf9f169f3e',
               key=0xc2f3f, length=28564, checksum_offset=0x45, key_offset=0x69, length_offset=0x7c),
}


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def transform(data, delta):
    if len(data) % 4:
        raise ValueError('Payload must contain complete 32-bit words')
    return b''.join(struct.pack('<I', (word + delta) & 0xffffffff)
                    for (word,) in struct.iter_unpack('<I', data))


def word_sum(data):
    if len(data) % 4:
        raise ValueError('Payload must contain complete 32-bit words')
    return sum(word for (word,) in struct.iter_unpack('<I', data)) & 0xffffffff


def inspect_package(raw, profile):
    """Check observed fields; deliberately not called a bootloader validator."""
    if len(raw) != 29696:
        raise ValueError('Unexpected complete file size')
    header = raw[:START]
    length = struct.unpack_from('>I', header, profile['length_offset'])[0]
    key = struct.unpack_from('>I', header, profile['key_offset'])[0]
    stored_sum = struct.unpack_from('>I', header, profile['checksum_offset'])[0]
    if length != profile['length'] or key != profile['key']:
        raise ValueError('Unexpected observed length/key fields')
    payload = transform(raw[START:START+length], -key)
    if word_sum(payload) != stored_sum:
        raise ValueError('Header word sum does not match decoded payload')
    if raw[START+length:] != b'\xff' * (len(raw)-START-length):
        raise ValueError('Unexpected trailing padding')
    if header[:8] != bytes.fromhex('200002feaa793611'):
        raise ValueError('Unexpected common header prefix')
    return payload, stored_sum


def load_template(path):
    raw = Path(path).read_bytes()
    for region, profile in PROFILES.items():
        if sha256(raw) == profile['sha256']:
            payload, checksum = inspect_package(raw, profile)
            return region, profile, raw, payload, checksum
    raise ValueError('Template must be one of the three SHA-256-identified originals')


def repack(template, payload, allow_modified=False):
    region, profile, raw, original, old_sum = load_template(template)
    if len(payload) != len(original):
        raise ValueError('Only same-length payloads are supported; resizing is unverified')
    modified = payload != original
    if modified and not allow_modified:
        raise ValueError('Modified payload requires --allow-modified; device acceptance is unverified')
    result = bytearray(raw)
    result[START:START+len(payload)] = transform(payload, profile['key'])
    struct.pack_into('>I', result, profile['checksum_offset'], word_sum(payload))
    result = bytes(result)
    recovered, new_sum = inspect_package(result, profile)
    if recovered != payload:
        raise ValueError('Internal payload round trip failed')
    if not modified and result != raw:
        raise ValueError('Original whole-file round trip failed')
    report = {
        'region': region, 'template_sha256': sha256(raw),
        'output_sha256': sha256(result), 'output_md5': hashlib.md5(result).hexdigest(),
        'output_bytes': len(result), 'payload_bytes': len(payload),
        'payload_sha256': sha256(payload), 'payload_modified': modified,
        'header_word_sum_before': f'0x{old_sum:08x}',
        'header_word_sum_after': f'0x{new_sum:08x}',
        'header_word_sum_offset': hex(profile['checksum_offset']),
        'known_header_fields_checked': True, 'payload_roundtrip_byte_exact': True,
        'whole_original_restored_byte_exact': result == raw,
        'device_acceptance_tested': False, 'manufacturer_signature_generated': False,
        'unknown_header_bytes': 'preserved; semantics and further validation unknown',
        'classification': 'experimental modified package' if modified else 'byte-exact original reconstruction',
    }
    return result, report


def exclusive_write(path, data):
    with Path(path).open('xb') as stream:
        stream.write(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest='command', required=True)
    dec = sub.add_parser('decode', help='Decode a SHA-256-identified original')
    dec.add_argument('original', type=Path)
    dec.add_argument('output_directory', type=Path)
    enc = sub.add_parser('encode', help='Repack using an identified original as template')
    enc.add_argument('--template', required=True, type=Path)
    enc.add_argument('--payload', required=True, type=Path)
    enc.add_argument('--output', required=True, type=Path)
    enc.add_argument('--allow-modified', action='store_true')
    args = parser.parse_args()
    try:
        if args.command == 'decode':
            region, profile, raw, payload, checksum = load_template(args.original)
            args.output_directory.mkdir(parents=True, exist_ok=False)
            for name, data in [('payload_decoded.analysis.dat', payload),
                               ('header_original.dat', raw[:START]),
                               ('trailer_original.dat', raw[START+len(payload):])]:
                exclusive_write(args.output_directory/name, data)
            report = dict(region=region, source_sha256=sha256(raw),
                          payload_sha256=sha256(payload), profile=profile,
                          header_word_sum=f'0x{checksum:08x}',
                          device_acceptance_tested=False)
            exclusive_write(args.output_directory/'codec_report.json',
                            (json.dumps(report, indent=2)+'\n').encode())
        else:
            if args.output.resolve() in {args.template.resolve(), args.payload.resolve()}:
                raise ValueError('Output must not overwrite either input')
            data, report = repack(args.template, args.payload.read_bytes(), args.allow_modified)
            if report['payload_modified'] and not args.output.name.endswith('.unverified.bin'):
                raise ValueError('Modified output must end in .unverified.bin')
            report_path = Path(str(args.output)+'.json')
            if args.output.exists() or report_path.exists():
                raise ValueError('Output or report already exists; choose a new name')
            exclusive_write(args.output, data)
            exclusive_write(report_path, (json.dumps(report, indent=2)+'\n').encode())
        print(json.dumps(report, indent=2))
    except (OSError, ValueError) as exc:
        parser.exit(2, f'Error: {exc}\n')


if __name__ == '__main__':
    main()
