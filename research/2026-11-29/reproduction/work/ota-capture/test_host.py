import pathlib,sys
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parent))
import build as b
cp=';'.join(str(p) for p in [b.OKHTTP,b.OKIO,b.JSON])
names=['CaptureArchive','CaptureCall','PatchHooks','HardwareFields']
sources=[b.WORK/'src/niu/patch/v5'/f'{n}.java' for n in names]+sorted((b.WORK/'test').rglob('*.java'))
b.run([b.JAVA.parent/'javac.exe','-encoding','UTF-8','-cp',cp,'-d',b.WORK/'test-classes',*sources])
for name in ['CaptureTests','HardwareTests','ReadTests']:b.run([b.JAVA,'-cp',str(b.WORK/'test-classes')+';'+cp,'niu.patch.v5.'+name])
