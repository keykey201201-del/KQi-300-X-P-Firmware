"""Inspect public candidate files and issue metadata without executing downloads."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import re
import urllib.request

from hunt_public_dumps import OUT, api

ROOT = Path(__file__).resolve().parents[2]


def discussion(repo):
    rows, errors = [], []
    for kind, prefix in [('issues',f'repos/{repo}/issues?state=all&'),
                         ('comments',f'repos/{repo}/issues/comments?')]:
        page = 1
        while True:
            data = api(prefix+f'per_page=100&page={page}')
            if not isinstance(data,list):
                errors.append(data)
                break
            for item in data:
                body = item.get('body') or ''
                urls = re.findall(r'https?://[^\s<>"\)]+',body)
                attachments = [u for u in urls if re.search(r'\.(bin|hex|elf|zip|7z|rar)(?:[?#]|$)|user-attachments',u,re.I)]
                rows.append({'kind':kind,'url':item.get('html_url'), 'title':item.get('title'),
                    'body_sha256':hashlib.sha256(body.encode()).hexdigest(),
                    'boot_dump_term_match':bool(re.search(r'bootloader|full.?flash|dump|SWD|ST.?Link',body,re.I)),
                    'candidate_links':attachments})
            if len(data)<100:
                break
            page += 1
            if page>10:
                errors.append({'pagination_limit_reached':True});break
    return {'repo':repo,'entries':rows,'errors':errors}


def main():
    inv = json.loads((OUT/'Repositoryinventar.json').read_text())
    known={}
    for p in (ROOT/'repository/300X').glob('*/*.bin'):
        data=p.read_bytes()
        known[hashlib.sha1(f'blob {len(data)}\0'.encode()+data).hexdigest()]=p.parent.name
    matches=[]
    for repo in inv['repositories']:
        for item in repo['candidates']:
            if item['sha'] in known:
                matches.append({'repo':repo['repo'],'path':item['path'],'region':known[item['sha']],
                    'git_blob_sha1':item['sha'],'classification':'byte-identical known OTA package; no additional bootloader'})
    # A differently named binary is a candidate until inspected, not a promised dump.
    candidate_repo='Meapsa/niu-kqi3-pro-hacking'
    entry=next(x for x in inv['repositories'] if x['repo']==candidate_repo)
    blob=next(x for x in entry['candidates'] if x['path']=='firmware_45kph.bin')
    url=f"https://raw.githubusercontent.com/{candidate_repo}/main/{blob['path']}"
    with urllib.request.urlopen(url,timeout=30) as response:
        raw=response.read(16*1024*1024+1)
    if len(raw)>16*1024*1024:
        raise ValueError('Candidate exceeds download bound')
    if hashlib.sha1(f'blob {len(raw)}\0'.encode()+raw).hexdigest()!=blob['sha']:
        raise ValueError('Downloaded file differs from recorded Git blob')
    (OUT/'candidate_KQi3_firmware_45kph.bin').write_bytes(raw)
    candidate={'url':url,'bytes':len(raw),'sha256':hashlib.sha256(raw).hexdigest(),
        'git_blob_sha1':blob['sha'],'prefix':raw[:16].hex(),
        'printable_versions':[m.group().decode() for m in re.finditer(rb'K[123AB][A-Z0-9]{5,}',raw)],
        'classification':'repository explicitly targets KQi3 Pro; not a proven 300X dump; downloaded as data only'}
    repos=['hjcday/KQi-300-X-P-Firmware','scooterhacking/niu_scooters',
        'BaesTheorem/niu-kqi','bryanjonas/ScooterHacking','Laufbursche42/niu-unlock',
        'Meapsa/niu-kqi3-pro-hacking','jerridev/300X-US','belveder79/NIUScooterHacking']
    with ThreadPoolExecutor(max_workers=3) as executor:
        discussions=list(executor.map(discussion,repos))
    report={'date':'2026-11-29','known_ota_blob_matches':matches,
            'other_binary_candidate':candidate,'public_discussions':discussions,
            'downloads_executed':False,'scooter_commands_sent':0}
    (OUT/'Kandidatenpruefung.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print('Known OTA blob matches:',len(matches))
    print('Downloaded candidate:',json.dumps(candidate))
    for row in discussions:
        print(json.dumps({'repo':row['repo'],'entries':len(row['entries']),
            'matches':[e for e in row['entries'] if e['boot_dump_term_match'] or e['candidate_links']],
            'errors':row['errors']}))


if __name__=='__main__':main()
