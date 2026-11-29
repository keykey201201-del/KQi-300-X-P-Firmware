"""Build a separately named capture-only APK; preserve the existing released APK."""
import hashlib, io, json, pathlib, struct, subprocess, zipfile, zlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
WORK = ROOT / 'work/ota-capture'
JAVA = pathlib.Path(r'C:\_codex\android-tools\jdk\jdk-17.0.21+9\bin\java.exe')
SDK = pathlib.Path(r'C:\_codex\android-tools\sdk')
ANDROID = SDK / 'platforms/android-36/android.jar'
LIB = SDK / 'cmdline-tools/latest/lib/external'
JARS = [LIB / s for s in [
 'com/android/tools/smali/smali-dexlib2/3.0.3/smali-dexlib2-3.0.3.jar',
 'com/android/tools/smali/smali-baksmali/3.0.3/smali-baksmali-3.0.3.jar',
 'com/android/tools/smali/smali-util/3.0.3/smali-util-3.0.3.jar',
 'com/google/guava/guava/32.0.1-jre/guava-32.0.1-jre.jar',
 'com/google/guava/failureaccess/1.0.1/failureaccess-1.0.1.jar',
 'com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar']]
APKSIGNER = SDK / 'build-tools/36.0.0/lib/apksigner.jar'
EDITOR = ROOT / 'tools/modern-patch/APKEditor-1.4.9.jar'
OKHTTP = ROOT / 'tools/modern-patch/okhttp-3.14.9.jar'
OKIO = ROOT / 'tools/modern-patch/okio-1.17.2.jar'
JSON = ROOT / 'tools/modern-patch/json-20240303.jar'
SOURCE = ROOT / 'dist/NIU_Patch.apk'
OUTPUT = ROOT / 'dist/NIU_Patch_OTA_Capture.apk'
def run(args):
    process = subprocess.run([str(a) for a in args], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, encoding='utf-8', errors='replace')
    print(process.stdout.strip())
    if process.returncode: raise SystemExit(process.returncode)
def main():
    for name in ['classes','dex','patched-dex']: (WORK/name).mkdir(exist_ok=True)
    compilecp = ';'.join(str(x) for x in [ANDROID,OKHTTP,OKIO])
    run([JAVA.parent/'javac.exe','-encoding','UTF-8','-source','8','-target','8','-cp',compilecp,'-d',WORK/'classes',*sorted((WORK/'src').rglob('*.java'))])
    run([JAVA,'-cp',SDK/'build-tools/36.0.0/lib/d8.jar','com.android.tools.r8.D8','--min-api','26','--lib',ANDROID,'--classpath',OKHTTP,'--classpath',OKIO,'--output',WORK/'dex',*sorted((WORK/'classes').rglob('*.class'))])
    cp = ';'.join(str(x) for x in [WORK,ANDROID,EDITOR,*JARS])
    run([JAVA.parent/'javac.exe','-encoding','UTF-8','-cp',cp,'-d',WORK,WORK/'CaptureTransplant.java',WORK/'CaptureManifest.java'])
    run([JAVA,'-Xmx768m','-cp',cp,'CaptureTransplant',SOURCE,WORK/'dex/classes.dex',WORK/'patched-dex'])
    run([JAVA,'-cp',cp,'CaptureManifest',SOURCE,WORK/'manifest.bin'])
    output = io.BytesIO()
    replacements = {'AndroidManifest.xml':(WORK/'manifest.bin').read_bytes(), **{n:(WORK/'patched-dex'/n).read_bytes() for n in ['classes2.dex','classes5.dex']}}
    with zipfile.ZipFile(SOURCE) as source, zipfile.ZipFile(output,'w') as target:
        for original in source.infolist():
            name=original.filename; upper=name.upper()
            if upper.startswith('META-INF/') and (upper.endswith(('.RSA','.DSA','.EC','.SF')) or upper=='META-INF/MANIFEST.MF'): continue
            data=replacements.get(name,source.read(name))
            info=zipfile.ZipInfo(name,original.date_time); info.external_attr=original.external_attr; info.compress_type=original.compress_type
            if info.compress_type==zipfile.ZIP_STORED:
                pad=-(output.tell()+30+len(name.encode()))%4
                if pad: info.extra=struct.pack('<HH',0xd935,pad)+b'\0'*pad
            target.writestr(info,data)
    run_sign=subprocess.run([str(JAVA),'-Xmx768m','-cp',str(ROOT/'work/modern-patch')+';'+str(APKSIGNER),'MemorySigner',str(ROOT/'signing/niu-parallel.p12'),str(ROOT/'signing/password.txt'),str(OUTPUT)],input=output.getvalue(),stdout=subprocess.PIPE,stderr=subprocess.PIPE)
    if run_sign.returncode: raise RuntimeError(run_sign.stderr.decode(errors='replace'))
    print(run_sign.stdout.decode().strip())
    digest=hashlib.file_digest(OUTPUT.open('rb'),'sha256').hexdigest()
    (ROOT/'dist/NIU_Patch_OTA_Capture_SHA256.txt').write_text(digest+'  '+OUTPUT.name+'\n',encoding='utf-8')
    report={'package':'com.niu.lxckb9p','base_version':'5.12.2','mode':'capture-only','source_apk_sha256':hashlib.file_digest(SOURCE.open('rb'),'sha256').hexdigest(),'apk_sha256':digest,'bytes':OUTPUT.stat().st_size,'parser_hooks':1,'disabled_scooter_update_methods':['w2','x2','y2'],'installed_on_user_device':False,'real_scooter_test':False}
    (WORK/'build-report.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(report))
if __name__=='__main__': main()
