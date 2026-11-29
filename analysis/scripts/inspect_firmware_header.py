"""Bounded offline candidate scan. Matches are observations, not a format proof."""
import hashlib
import json
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
report = {}
for path in sorted((ROOT / '300X').glob('*/*.bin')):
    raw = path.read_bytes()
    end = len(raw.rstrip(b'\xff'))
    key = struct.unpack_from('<I', raw, 0x410)[0]
    encoded = raw[0x400:end]
    plain = b''.join(struct.pack('<I', (v-key) & 0xffffffff)
                     for (v,) in struct.iter_unpack('<I', encoded))
    header = raw[:0x400]
    candidates = {'payload_length': len(plain), 'encoding_key': key}
    digests = {}
    for name, data in [('encoded_payload', encoded), ('decoded_payload', plain),
                       ('encoded_payload_and_padding', raw[0x400:])]:
        candidates[name+'_crc32'] = zlib.crc32(data)
        candidates[name+'_adler32'] = zlib.adler32(data)
        candidates[name+'_byte_sum32'] = sum(data) & 0xffffffff
        if len(data) % 4 == 0:
            for endian in '<>':
                candidates[name+'_word_sum32_'+endian] = sum(
                    v for (v,) in struct.iter_unpack(endian+'I', data)) & 0xffffffff
        for algorithm in ['md5', 'sha1', 'sha256']:
            value = hashlib.new(algorithm, data).digest()
            digests[name+'_'+algorithm] = {'hex': value.hex(),
                'header_offsets': [i for i in range(len(header)-len(value)+1)
                                   if header[i:i+len(value)] == value]}
    matches = {}
    for name, value in candidates.items():
        matches[name] = {'value': value, 'hex': hex(value), 'header_offsets': {
            endian: [i for i in range(len(header)-3)
                     if header[i:i+4] == value.to_bytes(4, endian)]
            for endian in ['little', 'big']}}
    report[path.parent.name] = {'source_sha256': hashlib.sha256(raw).hexdigest(),
        'common_prefix': header[:8].hex(), 'candidates': matches, 'digests': digests}
out = ROOT / 'analysis/results/header-candidates.json'
out.write_text(json.dumps(report, indent=2)+'\n', encoding='utf-8')
for region, info in report.items():
    print(region, {k: v for k, v in info['candidates'].items()
                   if any(v['header_offsets'].values())})
print(out)
