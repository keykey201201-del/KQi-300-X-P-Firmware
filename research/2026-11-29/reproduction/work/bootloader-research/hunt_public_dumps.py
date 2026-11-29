"""Public GitHub metadata search. GET only; no device access or external posts."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import re
import subprocess

OUT = Path(__file__).with_name('dump-hunt-20261129')
OUT.mkdir(exist_ok=True)


def api(endpoint):
    process = subprocess.run(['gh','api',endpoint], capture_output=True, text=True, encoding='utf-8')
    if process.returncode:
        return {'request_error': process.stderr.strip(), 'endpoint': endpoint}
    return json.loads(process.stdout)


def scan_repo(repo):
    slug = repo.replace('/', '_')
    tree = api(f'repos/{repo}/git/trees/HEAD?recursive=1')
    releases = api(f'repos/{repo}/releases?per_page=100')
    branches = api(f'repos/{repo}/branches?per_page=100')
    (OUT/(slug+'-tree.json')).write_text(json.dumps(tree, indent=2)+'\n', encoding='utf-8')
    (OUT/(slug+'-releases.json')).write_text(json.dumps(releases, indent=2)+'\n', encoding='utf-8')
    (OUT/(slug+'-branches.json')).write_text(json.dumps(branches, indent=2)+'\n', encoding='utf-8')
    files = [x for x in tree.get('tree',[]) if x['type']=='blob']
    candidates = [x for x in files if re.search(r'boot|dump|full.?flash|\.(bin|hex|elf|axf|srec|s19|zip|7z|rar)$', x['path'], re.I)]
    assets = [{'tag': release['tag_name'], 'name': asset['name'], 'size': asset['size'],
               'url': asset['browser_download_url']} for release in releases if isinstance(releases,list)
               for asset in release.get('assets',[])] if isinstance(releases,list) else []
    # Inspect additional branch trees rather than treating the default tree as all branches.
    additional = []
    if isinstance(branches, list):
        for branch in branches:
            if branch['commit']['sha'] == tree.get('sha'):
                continue
            extra = api(f"repos/{repo}/git/trees/{branch['commit']['sha']}?recursive=1")
            (OUT/(slug+'-branch-'+hashlib.sha256(branch['name'].encode()).hexdigest()[:8]+'.json')).write_text(json.dumps(extra,indent=2)+'\n',encoding='utf-8')
            different = [x for x in extra.get('tree',[]) if x['type']=='blob'
                and re.search(r'boot|dump|full.?flash|\.(bin|hex|elf|axf|srec|s19|zip|7z|rar)$', x['path'], re.I)]
            additional.append({'branch':branch['name'], 'candidates':different,'truncated':extra.get('truncated'), 'error':extra.get('request_error')})
    return dict(repo=repo,tree_sha=tree.get('sha'), tree_truncated=tree.get('truncated'),
                files=len(files),candidates=candidates,release_assets=assets,
                branches=[b['name'] for b in branches] if isinstance(branches,list) else branches,
                additional_branch_candidates=additional, errors=[x['request_error'] for x in [tree,releases,branches] if isinstance(x,dict) and 'request_error' in x])


def main():
    upstream = 'hjcday/KQi-300-X-P-Firmware'
    forks = api(f'repos/{upstream}/forks?per_page=100')
    (OUT/'upstream-forks.json').write_text(json.dumps(forks,indent=2)+'\n',encoding='utf-8')
    repos = [upstream, 'scooterhacking/niu_scooters', 'jerridev/300X-US',
             'bryanjonas/ScooterHacking', 'BaesTheorem/niu-kqi', 'belveder79/NIUScooterHacking',
             'Laufbursche42/niu-unlock', 'Laufbursche42/niu-update',
             'Meapsa/niu-kqi3-pro-hacking', 'zeeeeeelek/niu-kqi3-pro',
             'm67206444-afk/niu-kqi-300x-guide']
    repos += [x['full_name'] for x in forks if x['full_name']!='mojomedia1812/KQi-300-X-P-Firmware'] if isinstance(forks,list) else []
    repos = sorted(set(repos))
    with ThreadPoolExecutor(max_workers=3) as executor:
        results = list(executor.map(scan_repo,repos))
    report = {'date':'2026-11-29','method':'public GitHub GETs: default trees, branches, releases; no history-wide completeness claim',
              'repositories':results, 'own_published_analysis_excluded':True, 'vehicle_access':False}
    (OUT/'Repositoryinventar.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    for item in results:
        print(json.dumps({'repo':item['repo'],'files':item['files'],'branches':item['branches'],
            'candidates':[x['path'] for x in item['candidates']],
            'assets':[(x['name'],x['size']) for x in item['release_assets']], 'errors':item['errors']},ensure_ascii=False))
    print('Repositories:',len(results))


if __name__=='__main__': main()
