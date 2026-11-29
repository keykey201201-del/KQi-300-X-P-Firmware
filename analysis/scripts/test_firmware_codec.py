"""Offline integration tests against original files, never against a vehicle."""
import json
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest

import firmware_codec as codec

REPO = Path(__file__).resolve().parents[2]
DATA = REPO/'300X' if (REPO/'300X/DE').is_dir() else Path(__file__).resolve().parent


class CodecTests(unittest.TestCase):
    def originals(self):
        for region in codec.PROFILES:
            yield region, next((DATA/region).glob('*.bin'))

    def test_original_full_file_roundtrips(self):
        for region, path in self.originals():
            with self.subTest(region=region):
                _, profile, raw, payload, _ = codec.load_template(path)
                result, report = codec.repack(path, payload)
                self.assertEqual(result, raw)
                self.assertTrue(report['whole_original_restored_byte_exact'])
                self.assertFalse(report['device_acceptance_tested'])
                # Independent word-sum calculation, without the codec helper.
                expected = sum(int.from_bytes(payload[i:i+4], 'little')
                               for i in range(0, len(payload), 4)) & 0xffffffff
                self.assertEqual(int.from_bytes(raw[profile['checksum_offset']:
                    profile['checksum_offset']+4], 'big'), expected)

    def test_modified_payload_and_header_sum(self):
        for region, path in self.originals():
            for offset in [0x200, 0x1000, codec.PROFILES[region]['length']-4]:
                with self.subTest(region=region, offset=offset):
                    _, profile, raw, payload, _ = codec.load_template(path)
                    changed = bytearray(payload)
                    changed[offset] ^= 1
                    result, report = codec.repack(path, bytes(changed), True)
                    # Independent inverse, not inspect_package/transform.
                    recovered = b''.join(((int.from_bytes(result[i:i+4], 'little')
                        - profile['key']) & 0xffffffff).to_bytes(4, 'little')
                        for i in range(0x400, 0x400+len(payload), 4))
                    self.assertEqual(recovered, changed)
                    expected = sum(int.from_bytes(changed[i:i+4], 'little')
                        for i in range(0, len(changed), 4)) & 0xffffffff
                    pos = profile['checksum_offset']
                    self.assertEqual(int.from_bytes(result[pos:pos+4], 'big'), expected)
                    self.assertNotEqual(result[pos:pos+4], raw[pos:pos+4])
                    self.assertEqual(result[:pos], raw[:pos])
                    self.assertEqual(result[pos+4:0x400], raw[pos+4:0x400])
                    self.assertEqual(result[0x400+len(payload):], raw[0x400+len(payload):])
                    self.assertFalse(report['whole_original_restored_byte_exact'])
                    self.assertFalse(report['manufacturer_signature_generated'])

    def test_reject_modified_by_default_and_resizing(self):
        for region, path in self.originals():
            with self.subTest(region=region):
                _, _, _, payload, _ = codec.load_template(path)
                changed = bytes([payload[0] ^ 1])+payload[1:]
                with self.assertRaisesRegex(ValueError, 'allow-modified'):
                    codec.repack(path, changed)
                for value in [payload[:-1], payload[:-4], payload+b'\0'*4]:
                    with self.assertRaisesRegex(ValueError, 'same-length'):
                        codec.repack(path, value, True)

    def test_detect_corrupt_checksums_and_trailers(self):
        for region, path in self.originals():
            with self.subTest(region=region):
                _, profile, raw, _, _ = codec.load_template(path)
                for pos, expected in [(0x600, 'word sum'),
                        (profile['checksum_offset'], 'word sum'),
                        (len(raw)-1, 'padding')]:
                    bad = bytearray(raw)
                    bad[pos] ^= 1
                    with self.assertRaisesRegex(ValueError, expected):
                        codec.inspect_package(bytes(bad), profile)

    def test_unknown_template_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp)/'unknown.bin'
            path.write_bytes(b'\0'*29696)
            with self.assertRaisesRegex(ValueError, 'identified originals'):
                codec.load_template(path)

    def test_modular_arithmetic(self):
        data = struct.pack('<III', 0xffffffff, 1, 0x80000000)
        self.assertEqual(codec.transform(codec.transform(data, 0xc2f3f), -0xc2f3f), data)
        self.assertEqual(codec.word_sum(data), 0x80000000)
        with self.assertRaises(ValueError):
            codec.transform(b'\0', 1)

    def test_cli_and_no_overwrite(self):
        script = Path(codec.__file__)
        original = next((DATA/'DE').glob('*.bin'))
        with tempfile.TemporaryDirectory() as tmp:
            base = Path(tmp)
            def run(*args):
                return subprocess.run([sys.executable, str(script), *map(str,args)],
                    capture_output=True, text=True)
            result = run('decode', original, base/'decoded')
            self.assertEqual(result.returncode, 0, result.stderr)
            payload = base/'decoded/payload_decoded.analysis.dat'
            output = base/'reconstructed.bin'
            result = run('encode', '--template', original, '--payload', payload,
                         '--output', output)
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(output.read_bytes(), original.read_bytes())
            self.assertNotEqual(run('encode', '--template', original, '--payload', payload,
                                    '--output', output).returncode, 0)
            data = bytearray(payload.read_bytes()); data[0x300] ^= 1
            payload.write_bytes(data)
            result = run('encode', '--template', original, '--payload', payload,
                         '--output', base/'modified.bin', '--allow-modified')
            self.assertNotEqual(result.returncode, 0)
            result = run('encode', '--template', original, '--payload', payload,
                         '--output', base/'modified.unverified.bin', '--allow-modified')
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertFalse(json.loads(result.stdout)['device_acceptance_tested'])


if __name__ == '__main__':
    unittest.main(verbosity=2)
