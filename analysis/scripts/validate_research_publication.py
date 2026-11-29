"""Validate public derivatives and their boundaries, without private inputs."""
import hashlib
import json
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[2]
PUBLIC=ROOT/'research/2026-11-29'
PRIVATE=re.compile(r'^(?:vehicle_sn(?:_suffix|_sha256)?|sn|sn_id|serial_number|serialNumber|bleMac|blePassword|bleAes|bleSign|mac|imei|vin|device_id|user_id|userId|account_id|email|phone|access_token|refresh_token|token|authorization|cookie|set-cookie|password|secret|aesSecret|updateid)$',re.I)


def inspect(value):
    if isinstance(value,dict):
        for key,item in value.items():
            if PRIVATE.fullmatch(key) and item not in [None,'']:
                assert item=='<REDACTED>', key
            inspect(item)
    elif isinstance(value,list):
        for item in value:inspect(item)


def main():
    manifest=json.loads((PUBLIC/'publication-manifest.json').read_text(encoding='utf-8'))
    listed={x['path']:x for x in manifest['files']}
    actual={p.relative_to(PUBLIC).as_posix() for p in PUBLIC.rglob('*') if p.is_file()
            and p.name!='publication-manifest.json'}
    assert set(listed)==actual, (set(listed)-actual,actual-set(listed))
    known={hashlib.sha256(p.read_bytes()).hexdigest() for p in (ROOT/'300X').glob('*/*.bin')}
    known.add('883b82f63853d793365c28f1cfb2f831fd50acdcb3c728c5fa61e1bffe0bfa95')
    for name,entry in listed.items():
        path=PUBLIC/name
        raw=path.read_bytes()
        assert hashlib.sha256(raw).hexdigest()==entry['sha256'],name
        assert len(raw)==entry['bytes'],name
        assert path.suffix.lower() not in ['.p12','.jks','.keystore','.pem','.key','.apk'],name
        if path.suffix=='.bin':
            assert hashlib.sha256(raw).hexdigest() in known,name
        if path.suffix=='.json':inspect(json.loads(raw))
        assert b'PRIVATE KEY-----' not in raw,name
        assert b'notifications/unsubscribe-auth/' not in raw,name
        if path.suffix.lower() in ['.json','.md','.txt','.java','.py']:
            text=raw.decode('utf-8')
            assert not re.search(r'\beyJ[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b',text),name
            assert not re.search(r'[A-Za-z]:[\\/]Users[\\/]',text),name
    captures=PUBLIC/'ota/captures'
    assert len(list(captures.glob('*/metadata.json')))==45
    assert len(list(captures.glob('*/request-context.json')))==43
    assert not list(PUBLIC.rglob('http-response-body.bin'))
    missing=[]
    for path in captures.glob('*/decoded-response.json'):
        response=json.loads(path.read_text(encoding='utf-8'))
        if response.get('status')==1306:missing.append(path)
    assert missing
    report=json.loads((PUBLIC/'ota/historical/NIU_300P_Abfrage_2026-11-29/Pruefergebnis.json').read_text(encoding='utf-8'))
    assert report['query_without_sn_niu_status']==1306
    assert not report['new_300p_firmware_obtained']
    apk=json.loads((PUBLIC/'capture/publication-verification.json').read_text(encoding='utf-8'))
    assert apk['host_total_assertions']==93
    assert apk['apk_sha256']=='abe6d6918e188bb36dc9a89e543250e15761765bf5f5e689369848a41335ff83'
    assert apk['offline_apk_checks_passed']
    print(f'Public research verified: {len(listed)} files, 45 captures, 43 contexts; private identity fields redacted; no opaque transport bodies or signing files')


if __name__=='__main__':main()
