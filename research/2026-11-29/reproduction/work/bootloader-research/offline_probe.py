"""Offline evidence only: source audit, known header model, original SDK CRC code.

No Android, ADB, BLE, serial, socket or network operations. The tiny interpreter
supports only the instructions in three integer CRC routines extracted from the
unmodified official APK; it is not a bootloader emulator.
"""
import csv
import hashlib
import json
from pathlib import Path
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
APK = HERE/'original-5.12.2'
sys.path.insert(0, str(ROOT/'repository/analysis/scripts'))
import firmware_codec as codec


def sha(data):
    return hashlib.sha256(data).hexdigest()


def method(text, signature):
    matches = [m for m in re.finditer(r'^\.method .*?^\.end method', text, re.M | re.S)
               if signature in m.group().splitlines()[0]]
    if len(matches) != 1:
        raise ValueError(f'Expected one method: {signature}; got {len(matches)}')
    return matches[0].group()


class IntegerSmali:
    """Restricted, fail-closed instruction interpreter for SDK CRC f/e/k only."""
    def __init__(self, text):
        self.code = {}
        self.labels = {}
        for signature in ['f(I[B)I', 'e(II[BI)I', 'k(I)[I']:
            instructions, labels = [], {}
            for line in method(text, signature).splitlines()[1:-1]:
                line = line.strip()
                if not line or line.startswith('.'):
                    continue
                if line.startswith(':'):
                    labels[line] = len(instructions)
                else:
                    instructions.append(line)
            name = signature[0]
            self.code[name], self.labels[name] = instructions, labels

    def call(self, name, args):
        regs = {'p'+str(i): v for i, v in enumerate(args)}
        code, labels = self.code[name], self.labels[name]
        pc, steps, last = 0, 0, None
        def val(operand):
            return regs[operand] if operand in regs else int(operand, 0)
        while pc < len(code):
            steps += 1
            if steps > 2000000:
                raise RuntimeError('Instruction budget exceeded')
            line = code[pc]
            pc += 1
            op, _, operands = line.partition(' ')
            parts = [x.strip() for x in operands.split(',')]
            if op.startswith('const'):
                regs[parts[0]] = int(parts[1], 0)
            elif op == 'array-length':
                regs[parts[0]] = len(val(parts[1]))
            elif op == 'new-array':
                if parts[2] != '[I':
                    raise ValueError('Only int arrays supported')
                regs[parts[0]] = [0]*val(parts[1])
            elif op in ['move', 'move-result', 'move-result-object']:
                regs[parts[0]] = last if op.startswith('move-result') else val(parts[1])
            elif op.startswith('invoke-static'):
                match = re.fullmatch(r'\{([^}]*)\}, Lk0/a;->([fek])\(.*', operands)
                if not match:
                    raise ValueError(f'Unapproved invocation: {line}')
                last = self.call(match[2], [val(x.strip()) for x in match[1].split(',')])
            elif op.startswith('return'):
                return val(parts[0])
            elif op in ['aget', 'aget-byte']:
                value = val(parts[1])[val(parts[2])]
                if op == 'aget-byte' and value >= 128:
                    value -= 256
                regs[parts[0]] = value
            elif op == 'aput':
                val(parts[1])[val(parts[2])] = val(parts[0])
            elif op.startswith(('and-int', 'xor-int', 'add-int', 'ushr-int')):
                dest = parts[0]
                left, right = (val(dest), val(parts[1])) if '/2addr' in op else (val(parts[1]), val(parts[2]))
                if op.startswith('and'):
                    value = left & right
                elif op.startswith('xor'):
                    value = left ^ right
                elif op.startswith('add'):
                    value = left + right
                else:
                    value = (left & 0xffffffff) >> (right & 31)
                regs[dest] = value & 0xffffffff
            elif op == 'if-ge':
                if val(parts[0]) >= val(parts[1]):
                    pc = labels[parts[2]]
            elif op == 'if-eqz':
                if val(parts[0]) == 0:
                    pc = labels[parts[1]]
            elif op.startswith('goto'):
                pc = labels[parts[0]]
            else:
                raise ValueError(f'Unsupported instruction: {line}')
        raise ValueError('Method fell through without return')


def independent_crc(raw, polynomial):
    value = 0xffff
    for byte in raw:
        value ^= byte
        for _ in range(8):
            value = (value >> 1) ^ (polynomial if value & 1 else 0)
    return value


def main():
    source = APK/'smali_classes4/k0/a.smali'
    text = source.read_text(encoding='utf-8')
    vm = IntegerSmali(text)
    checks = []
    for raw in [b'', b'123456789', bytes(range(256))]:
        for polynomial in [0xa001, 0xe38a]:
            result = vm.call('f', [polynomial, raw])
            if result != independent_crc(raw, polynomial):
                raise ValueError('Interpreter and independent CRC differ')
            checks.append({'input_sha256': sha(raw), 'bytes': len(raw),
                           'polynomial': hex(polynomial), 'crc': hex(result)})
    if vm.call('f', [0xa001, b'123456789']) != 0x4b37:
        raise ValueError('CRC-16/MODBUS known-answer test failed')
    cases, application = {}, {}
    for region, profile in codec.PROFILES.items():
        original = next((ROOT/'repository/300X'/region).glob('*.bin'))
        _, _, raw, payload, _ = codec.load_template(original)
        changed = bytearray(payload)
        changed[0x300] ^= 1
        encoded, record = codec.repack(original, bytes(changed), True)
        stale = bytearray(encoded)
        stale[:0x400] = raw[:0x400]
        try:
            codec.inspect_package(bytes(stale), profile)
        except ValueError as exc:
            if 'word sum' not in str(exc):
                raise
            stale_failed = True
        else:
            raise ValueError('Stale header was not detected')
        crcs = {}
        for polynomial in [0xa001, 0xe38a]:
            pair = {}
            for label, data in [('original', raw), ('modified', encoded)]:
                value = vm.call('f', [polynomial, data])
                if value != independent_crc(data, polynomial):
                    raise ValueError('SDK-code CRC differs from independent implementation')
                pair[label] = hex(value)
            crcs[hex(polynomial)] = pair
        cases[region] = dict(repack=record, original_md5=hashlib.md5(raw).hexdigest(),
            original_md5_still_matches_modified=hashlib.md5(raw).digest()==hashlib.md5(encoded).digest(),
            stale_header_rejected_by_observed_word_sum_model=stale_failed,
            sdk_crc_over_entire_file=crcs, default_16_byte_packet_count=len(raw)//16,
            bootloader_acceptance='unknown; no bootloader execution or device test')
        refs = list(csv.DictReader((ROOT/'repository/analysis/evidence'/region/'references.tsv').open(), delimiter='\t'))
        calls = [x for x in refs if 'CALL' in x['type']]
        outside = []
        for ref in calls:
            if re.fullmatch('[0-9a-fA-F]+', ref['to']):
                target = int(ref['to'],16)
                if not 0x01000000 <= target < 0x01000000+len(payload):
                    outside.append(ref)
        application[region] = dict(payload_bytes=len(payload),
            reset_vector=hex(struct.unpack_from('<I', payload, 4)[0]),
            reset_indirect_targets=[hex(struct.unpack_from('<I', payload, offset)[0]) for offset in [0x168,0x16c]],
            ghidra_call_references=len(calls), ghidra_call_references_outside_payload=outside,
            limitation='Exported Ghidra references are incomplete for indirect calls and jump tables; absence is not proof.')
    report = dict(date='2026-11-29', scooter_commands_sent=0, update_started=False,
        bootloader_emulated=False, crc_interpreter_scope='official SDK integer routines f/e/k only',
        official_apk_sha256=sha((ROOT/'work/official-5.12.2/com.niu.manager.apk').read_bytes()),
        sdk_crc_source_sha256=sha(source.read_bytes()), crc_known_answer_and_cross_checks=checks,
        firmware_cases=cases, application_static_audit=application,
        conclusion='Known repack invariants and SDK transport CRC verified offline. Device acceptance remains unknown.')
    audited = [
        ('smali_classes5/com/niu/cloud/modules/skate/SkateOtaActivity.smali',
         ['w2(Lcom/niu/cloud/modules/skate/util/f;)V',
          'x2(Lcom/niu/blesdk/ble/b;Lcom/niu/cloud/modules/skate/util/f;J)V']),
        ('smali_classes4/com/niu/blesdk/ble/m0.smali',
         ['I(Landroid/content/Context;Lcom/niu/blesdk/ble/m0$d;Lcom/niu/blesdk/ble/m0;Lcom/niu/blesdk/ble/b;Lg0/i;)V']),
        ('smali_classes5/com/niu/cloud/modules/carble/d.smali', ['M(Ljava/lang/String;Z)J']),
        ('smali_classes3/com/niu/net/http/okhttp/callback/FileCallBack.smali', []),
        ('smali_classes5/com/niu/cloud/modules/skate/SkateOtaActivity$d.smali', []),
    ]
    report['audited_app_sources'] = []
    excerpts = []
    for name, signatures in audited:
        data = (APK/name).read_bytes()
        content = data.decode('utf-8')
        bodies = [method(content, signature) for signature in signatures] if signatures else [content]
        hits = [line.strip() for body in bodies for line in body.splitlines()
                if re.search(r'java/security/(Signature|MessageDigest);->|RSAPublicKey|ECDSA|const-string[^\n]*"[Mm][Dd]5"', line)]
        report['audited_app_sources'].append(dict(path=name, sha256=sha(data), methods=signatures or ['whole_class'],
            direct_standard_digest_or_signature_references=hits,
            limitation='Direct-reference scan only; not proof that all possible checks are absent'))
        for body in bodies[:2]:
            # No user/device state exists in these static file-loader/CRC paths.
            excerpts.append(name+'\n'+'\n'.join(line for line in body.splitlines()
                if line.strip() and not line.strip().startswith('.line')))
    (HERE/'App-Belege.txt').write_text('\n\n'.join(excerpts)+'\n', encoding='utf-8')
    (HERE/'Offline-Ergebnisse.json').write_text(json.dumps(report, indent=2)+'\n', encoding='utf-8')
    (HERE/'CRC-Originalmethoden.smali.txt').write_text('\n\n'.join(method(text, x) for x in ['f(I[B)I', 'e(II[BI)I', 'k(I)[I'])+'\n', encoding='utf-8')
    print(json.dumps({'crc_selfchecks': len(checks), 'regions': {
        r: {'transport_crc': c['sdk_crc_over_entire_file'], 'acceptance': c['bootloader_acceptance']}
        for r,c in cases.items()}, 'output': str(HERE/'Offline-Ergebnisse.json')}, indent=2))


if __name__ == '__main__':
    main()
