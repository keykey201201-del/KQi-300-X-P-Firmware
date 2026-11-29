"""Decode NIU 300X analysis copies. Standard-library decoder; optional Capstone listing."""
import argparse,hashlib,json,pathlib,re,struct,sys,zipfile
def decode(source,output):
    raw=source.read_bytes();start=0x400;end=len(raw.rstrip(b'\xff'))
    if end<=0x42c or end%4:raise ValueError('Unexpected payload boundaries')
    key=struct.unpack_from('<I',raw,0x410)[0]
    if not all(struct.unpack_from('<I',raw,i)[0]==key for i in range(0x410,0x42c,4)):raise ValueError('Repeated vector slots do not match')
    words=struct.unpack(f'<{(end-start)//4}I',raw[start:end])
    payload=b''.join(struct.pack('<I',(v-key)&0xffffffff) for v in words)
    vectors=struct.unpack_from('<48I',payload)
    if not 0x20000000<=vectors[0]<=0x20010000:raise ValueError('Implausible initial stack pointer')
    if not all(v==0 or (v&1 and 0x01000000<=v<0x01000000+len(payload)) for v in vectors[1:]):raise ValueError('Invalid vector address')
    if payload[0x148:0x150]!=bytes.fromhex('0748804707480047'):raise ValueError('Unexpected reset handler')
    encoded=b''.join(struct.pack('<I',(v+key)&0xffffffff) for v in struct.unpack(f'<{len(payload)//4}I',payload))
    reconstructed=raw[:start]+encoded+raw[end:]
    assert reconstructed==raw
    output.mkdir(parents=True,exist_ok=True)
    (output/'payload_decoded.analysis.dat').write_bytes(payload)
    (output/'header_original.dat').write_bytes(raw[:start])
    (output/'trailer_original.dat').write_bytes(raw[end:])
    strings=[{'payload_offset':hex(m.start()),'original_file_offset':hex(m.start()+start),'value':m.group().decode('ascii')} for m in re.finditer(rb'[\x20-\x7e]{5,}',payload)]
    (output/'strings.json').write_text(json.dumps(strings,indent=2)+'\n',encoding='utf-8')
    versions=[x for x in strings if re.search(r'KBE\d{2}[DM]\d{2}',x['value'])]
    assert versions
    listing=False
    try:
        from capstone import Cs,CS_ARCH_ARM,CS_MODE_THUMB,CS_MODE_MCLASS
        dis=Cs(CS_ARCH_ARM,CS_MODE_THUMB|CS_MODE_MCLASS);dis.skipdata=True
        lines=['Linear ARM Thumb listing; embedded data may also appear as instructions. Not recovered source code.']
        lines += [f'0x{a:08X} | original file 0x{a-0x01000000+start:06X} | {m:10s} {o}' for a,size,m,o in dis.disasm_lite(payload[0xc0:],0x010000c0)]
        (output/'thumb_disassembly.txt').write_text('\n'.join(lines)+'\n',encoding='utf-8');listing=True
    except ImportError:pass
    report={'source_file':source.name,'source_bytes':len(raw),'source_sha256':hashlib.sha256(raw).hexdigest(),'method':'P = (C - K) modulo 2**32; aligned 32-bit little-endian words','key':hex(key),'payload_original_file_offset':hex(start),'payload_bytes':len(payload),'payload_sha256':hashlib.sha256(payload).hexdigest(),'header_bytes_preserved_uninterpreted':start,'ff_trailer_bytes_preserved':len(raw)-end,'full_file_roundtrip_byte_exact':True,'reconstructed_sha256':hashlib.sha256(reconstructed).hexdigest(),'vector_table_verified':True,'initial_stack_pointer':hex(vectors[0]),'reset_handler':hex(vectors[1]),'version_strings':versions,'linear_thumb_listing_written':listing,'firmware_modified_or_installed_on_scooter':False}
    (output/'decode_report.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    return report
def main():
    p=argparse.ArgumentParser();p.add_argument('source',type=pathlib.Path);p.add_argument('output',type=pathlib.Path);a=p.parse_args();print(json.dumps(decode(a.source,a.output),indent=2))
if __name__=='__main__':main()
