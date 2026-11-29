"""Read-only string inventory of the locally stored official APK."""
import json
from pathlib import Path
import re
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[2]
pattern = re.compile(r'boot|flash|dump|memory|read\.|foc_app|foc_func', re.I)
found = {}
with zipfile.ZipFile(ROOT/'work/official-5.12.2/com.niu.manager.apk') as apk:
    for name in apk.namelist():
        if not re.fullmatch(r'classes[0-9]*\.dex', name):
            continue
        raw = apk.read(name)
        count, offset = struct.unpack_from('<II', raw, 0x38)
        values = []
        for i in range(count):
            pos = struct.unpack_from('<I', raw, offset+i*4)[0]
            while raw[pos] & 128:
                pos += 1
            pos += 1
            value = raw[pos:raw.find(b'\0', pos)].decode('utf-8', 'replace')
            if len(value) < 150 and pattern.search(value):
                values.append(value)
        found[name] = values
output = Path(__file__).with_name('DEX-Lesepfad-Strings.json')
output.write_text(json.dumps(found, indent=2, ensure_ascii=False)+'\n', encoding='utf-8')
for value in sorted(set(v for values in found.values() for v in values)):
    if any(key in value.lower() for key in ['read.', 'foc_app', 'foc_func', 'boot_ver', 'flash_read', 'readflash', 'bootloader']):
        print(value)
print('All filtered strings saved:', output)
