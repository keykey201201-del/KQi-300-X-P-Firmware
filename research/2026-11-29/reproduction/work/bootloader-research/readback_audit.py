"""Static audit only: no device, ADB, Bluetooth or network access."""
import hashlib
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
APK = HERE/'original-5.12.2'
out = {}
for name in ['a', 'b']:
    path = APK/f'smali_classes5/b1/{name}.smali'
    raw = path.read_bytes()
    text = raw.decode('utf-8')
    fields = sorted(set(re.findall(r'^\.field[^\n]*Ljava/lang/String; = "([a-z][a-z0-9]*_[a-z0-9_]+)"', text, re.M)))
    candidates = [value for value in fields if re.search(r'boot|flash|firmware|memory|dump', value, re.I)]
    out[name] = dict(source=str(path.relative_to(ROOT)), sha256=hashlib.sha256(raw).hexdigest(),
                    declared_named_fields_count=len(fields), declared_named_fields=fields,
                    boot_flash_memory_name_matches=candidates,
                    foc_fields=[value for value in fields if value.startswith('foc_')])

references = [
    ('smali_classes4/com/niu/blesdk/ble/protocol/m.smali', 'read-field-list object', [19,33,154]),
    ('smali_classes4/com/niu/blesdk/ble/protocol/e.smali', 'named data-field object', [7,9,11,13,15,643]),
    ('smali_classes4/com/niu/blesdk/ble/n0.smali', 'request builder: named field IDs vs values', [1344,14706,14792,14855,14871,14883]),
    ('smali_classes5/com/niu/cloud/modules/carble/d.smali', 'read.ota.ver builds version-field lists', [7077,7081,7334,7418,7427]),
    ('smali_classes4/com/niu/blesdk/ble/m0.smali', 'OTA transfer path, not a demonstrated dump API', [670,723,1186,1198,3606,7168]),
]
sources = []
for relative, purpose, lines in references:
    raw = (APK/relative).read_bytes()
    sources.append(dict(path=str((APK/relative).relative_to(ROOT)), sha256=hashlib.sha256(raw).hexdigest(),
                        purpose=purpose, line_references=lines))
report = dict(date='2026-11-29', actual_vehicle='user KQi 300X; no live vehicle interaction during this audit',
              official_app='5.12.2', dictionaries=out, sources=sources,
              scooter_commands_sent=0, bootloader_mode_entered=False, update_started=False,
              demonstrated_safe_bootloader_dump_command=None,
              result='No evidenced read-only bootloader/flash dump path found in the audited app/protocol.',
              limitation='Static negative result; undocumented or differently implemented device commands are not excluded.')
output = HERE/'Readback-Ergebnisse.json'
output.write_text(json.dumps(report, indent=2, ensure_ascii=False)+'\n', encoding='utf-8')
print(json.dumps({key:{'named_fields':value['declared_named_fields_count'],
                       'matches':value['boot_flash_memory_name_matches'],
                       'foc_fields':value['foc_fields']} for key,value in out.items()}, indent=2))
print(output)
