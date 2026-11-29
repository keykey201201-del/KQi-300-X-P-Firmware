"""Refresh public derivative hashes after intentional documentation changes."""
import hashlib
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]/'research/2026-11-29'
manifest=ROOT/'publication-manifest.json'
data=json.loads(manifest.read_text(encoding='utf-8'))
prior={item['path']:item for item in data['files']}
rows=[]
for path in sorted(ROOT.rglob('*')):
    if not path.is_file() or path==manifest:continue
    name=path.relative_to(ROOT).as_posix()
    raw=path.read_bytes()
    row=prior.get(name,{'path':name,'source':'authored or reverified for this publication',
                        'transformation':'public documentation or offline verification'})
    row.update(bytes=len(raw),sha256=hashlib.sha256(raw).hexdigest())
    rows.append(row)
data['files']=rows
manifest.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8',newline='\n')
print('Public manifest entries:',len(rows))
