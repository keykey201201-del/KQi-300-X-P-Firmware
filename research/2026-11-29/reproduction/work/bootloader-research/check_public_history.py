"""Read public Git history without checking out or executing repository files."""
import json
from pathlib import Path
import re
import subprocess

OUT = Path(__file__).with_name('dump-hunt-20261129')


def run(args):
    p = subprocess.run(args,capture_output=True,text=True,encoding='utf-8')
    if p.returncode:
        raise RuntimeError(p.stderr)
    return p.stdout


results=[]
for repo in ['hjcday/KQi-300-X-P-Firmware','jerridev/300X-US','scooterhacking/niu_scooters']:
    target=OUT/(repo.replace('/','_')+'.git')
    if not target.exists():
        run(['git','clone','--mirror','https://github.com/'+repo+'.git',str(target)])
    prefix=['git','--git-dir='+str(target)]
    objects=run(prefix+['rev-list','--objects','--all'])
    files=[]
    for line in objects.splitlines():
        parts=line.split(' ',1)
        if len(parts)==2 and re.search(r'boot|dump|full.?flash|\.(bin|hex|elf|axf|zip|7z|rar)$',parts[1],re.I):
            kind=run(prefix+['cat-file','-t',parts[0]]).strip()
            if kind=='blob':
                files.append({'sha':parts[0],'path':parts[1],
                    'bytes':int(run(prefix+['cat-file','-s',parts[0]]))})
    item={'repo':repo,'commits':int(run(prefix+['rev-list','--count','--all'])),
          'candidate_historical_blobs':files,
          'boot_dump_named_paths':[x for x in files if re.search(r'boot|dump|full.?flash',x['path'],re.I)]}
    results.append(item)
    print(json.dumps(item))
(OUT/'Historienpruefung.json').write_text(json.dumps(results,indent=2)+'\n',encoding='utf-8')
