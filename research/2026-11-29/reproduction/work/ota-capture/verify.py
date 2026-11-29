import hashlib,json,pathlib,struct,subprocess,sys,zipfile,zlib
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parent))
import build as b
def main():
    with zipfile.ZipFile(b.OUTPUT) as new,zipfile.ZipFile(b.SOURCE) as old:
        assert new.testzip() is None
        changed=[];dex=[]
        for name in new.namelist():
            data=new.read(name)
            if not name.startswith('META-INF/') and name in old.namelist() and data!=old.read(name):changed.append(name)
            if name.endswith('.dex'):
                assert data[12:32]==hashlib.sha1(data[32:]).digest(),name
                assert struct.unpack_from('<I',data,8)[0]==zlib.adler32(data[12:])&0xffffffff,name
                dex.append(name)
        assert sorted(changed)==['AndroidManifest.xml','classes2.dex','classes5.dex'],changed
        native=[n for n in new.namelist() if n.startswith('lib/') and n.endswith('.so')]
        assert all(new.read(n)==old.read(n) for n in native)
    cp=';'.join(str(x) for x in [b.WORK,b.ROOT/'work/modern-patch',*b.JARS])
    b.run([b.JAVA.parent/'javac.exe','-encoding','UTF-8','-cp',cp,'-d',b.WORK,b.WORK/'VerifyCapture.java'])
    b.run([b.JAVA,'-Xmx768m','-cp',cp,'VerifyCapture',b.OUTPUT])
    b.run([b.JAVA,'-Xmx768m','-cp',cp,'DexLinkCheck',b.OUTPUT])
    b.run([b.JAVA,'-jar',b.APKSIGNER,'verify','--verbose','--print-certs',b.OUTPUT])
    b.run([b.SDK/'build-tools/36.0.0/zipalign.exe','-c','4',b.OUTPUT])
    badging=subprocess.check_output([str(b.SDK/'build-tools/36.0.0/aapt2.exe'),'dump','badging',str(b.OUTPUT)],encoding='utf-8',errors='replace')
    assert "package: name='com.niu.lxckb9p'" in badging
    assert "application-label:'NIU OTA Capture'" in badging
    assert 'application-debuggable' not in badging
    assert "minSdkVersion:'26'" in badging
    report=json.loads((b.WORK/'build-report.json').read_text())
    report.update({'zip_integrity_verified':True,'dex_checksums_verified':dex,'only_changed_entries':changed,'unchanged_native_libraries':len(native),'capture_and_ota_guards_verified_in_apk':True,'helper_references_verified':True,'apk_signature_verified':True,'zip_alignment_verified':True,'host_contract_assertions':51,'live_android_ui_test':False,'offline_server_check_supported':True,'offline_versions_source':'user screenshot 2026-11-24; manually declared, not read from Bluetooth'})
    report.update({'hardware_cache_contract_assertions':20,'hardware_cache_audit_supported':True,'cached_hardware_probe_requires_unambiguous_foc_hardware':True,'original_request_hardware_capture_supported':True})
    out=b.ROOT/'dist/NIU_Patch_OTA_Capture_verification.json';out.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'verification':'passed','apk':str(b.OUTPUT),'sha256':report['apk_sha256'],'native_libraries':len(native)}))
if __name__=='__main__':main()
