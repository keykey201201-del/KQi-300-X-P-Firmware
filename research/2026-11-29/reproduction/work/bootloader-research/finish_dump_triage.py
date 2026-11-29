"""Finish candidate comparison and identify public attachments by HTTP metadata."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import subprocess
import urllib.request

OUT=Path(__file__).with_name('dump-hunt-20261129')
triage=json.loads((OUT/'Kandidatenpruefung.json').read_text())
inv=json.loads((OUT/'Repositoryinventar.json').read_text())
historical=json.loads((OUT/'Historienpruefung.json').read_text())
mirror=OUT/'scooterhacking_niu_scooters.git'
original=subprocess.check_output(['git','--git-dir='+str(mirror),'cat-file','blob','05f5d533e8f332a10394f0494494d83405ac52c0'])
candidate=(OUT/'candidate_KQi3_firmware_45kph.bin').read_bytes()
comparison={'reference':'scooterhacking/niu_scooters KQi3 Pro US OTA',
    'original_bytes':len(original),'candidate_bytes':len(candidate),
    'original_sha256':hashlib.sha256(original).hexdigest(),
    'candidate_sha256':hashlib.sha256(candidate).hexdigest(),
    'differing_positions':sum(a!=b for a,b in zip(original,candidate)),
    'classification':'same-length KQi3 Pro OTA derivative; no extra bootloader area added; no 300X provenance'}
links=sorted(set(url for row in triage['public_discussions'] if row['repo'] in
    ['hjcday/KQi-300-X-P-Firmware','scooterhacking/niu_scooters']
    for entry in row['entries'] for url in entry['candidate_links']))


def inspect(url):
    try:
        with urllib.request.urlopen(urllib.request.Request(url,method='HEAD'),timeout=20) as response:
            result={'url':url,'http_status':response.status,'content_type':response.headers.get('Content-Type'),
                    'content_length':response.headers.get('Content-Length')}
        if '/files/' in url and url.endswith('.txt'):
            with urllib.request.urlopen(url,timeout=20) as response:
                data=response.read(128*1024+1)
            if len(data)>128*1024:
                result['body_limit_exceeded']=True
            else:
                (OUT/'public_attachment_descriptor.txt').write_bytes(data)
                result['body_sha256']=hashlib.sha256(data).hexdigest()
                result['body_excerpt']=data.decode('utf-8','replace')[:2500]
        return result
    except Exception as exc:
        return {'url':url,'error':str(exc),'classification':'access failure is not evidence of absence'}


with ThreadPoolExecutor(max_workers=3) as executor:
    attachments=list(executor.map(inspect,links))
summary={'date':'2026-11-29','repositories':len(inv['repositories']),
    'default_tree_file_entries':sum(r['files'] for r in inv['repositories']),
    'branches_listed':sum(len(r['branches']) for r in inv['repositories'] if isinstance(r['branches'],list)),
    'release_assets_found':sum(len(r['release_assets']) for r in inv['repositories']),
    'known_300x_ota_matches':len(triage['known_ota_blob_matches']),
    'historical_commits_examined':sum(r['commits'] for r in historical),
    'public_issue_and_comment_entries_examined':sum(len(r['entries']) for r in triage['public_discussions']),
    'discussion_errors':[{'repo':r['repo'],'errors':r['errors']} for r in triage['public_discussions'] if r['errors']],
    'foreign_ota_candidate_comparison':comparison,'attachments':attachments,
    'validated_300x_bootloader_or_fullflash_dumps_found':0,
    'scooter_commands_sent':0,'update_started':False}
(OUT/'Suchergebnis.json').write_text(json.dumps(summary,indent=2)+'\n',encoding='utf-8')
print(json.dumps(summary,indent=2))
