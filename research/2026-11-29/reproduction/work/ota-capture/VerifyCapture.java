import java.util.*;
import java.util.zip.*;
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.dexbacked.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
public class VerifyCapture {
    public static void main(String[] args) throws Exception {
        int http=0,parser=0,guards=0,forbidden=0;
        try(ZipFile zip=new ZipFile(args[0])) {
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement(); if(!e.getName().matches("classes[0-9]*\\.dex"))continue;
                DexBackedDexFile dex=new DexBackedDexFile(null,zip.getInputStream(e).readAllBytes());
                for(ClassDef c:dex.getClasses()) {
                    if(c.getType().equals("Lniu/patch/v5/OtaRules;")||c.getType().equals("Lniu/patch/v5/CachedCall;"))forbidden++;
                    for(Method m:c.getMethods()) {
                        if(m.getImplementation()==null)continue;
                        List<Instruction> code=new ArrayList<>();for(Instruction i:m.getImplementation().getInstructions())code.add(i);
                        if(c.getType().equals("Lcom/niu/cloud/modules/skate/SkateOtaActivity;")&&Arrays.asList("w2","x2","y2").contains(m.getName())) {
                            if(code.size()!=1||code.get(0).getOpcode()!=Opcode.RETURN_VOID)throw new AssertionError("Unblocked OTA method "+m.getName()); guards++;
                        }
                        for(Instruction i:code)if(i instanceof ReferenceInstruction) {
                            Reference r=((ReferenceInstruction)i).getReference();if(!(r instanceof MethodReference))continue;
                            MethodReference ref=(MethodReference)r;
                            if(c.getType().equals("Lcom/niu/cloud/utils/http/m;")&&m.getName().equals("T")&&ref.getDefiningClass().equals("Lniu/patch/v5/PatchHooks;")&&ref.getName().equals("newCall"))http++;
                            if(c.getType().equals("Lcom/niu/cloud/utils/http/z;")&&m.getName().equals("g")&&ref.getDefiningClass().equals("Lniu/patch/v5/PatchHooks;")&&ref.getName().equals("responseForParser"))parser++;
                            if(c.getType().startsWith("Lniu/patch/v5/")&&ref.getDefiningClass().startsWith("Lcom/niu/blesdk/"))throw new AssertionError("Capture helper references BLE SDK");
                        }
                    }
                }
            }
        }
        if(http!=1||parser!=1||guards!=3||forbidden!=0)throw new AssertionError("http="+http+" parser="+parser+" guards="+guards+" forbidden="+forbidden);
        System.out.println("PASS: actual APK contains original-call capture hook and parser interception; three scooter transfer/download methods are return-only; old manual firmware helpers absent; no BLE SDK calls in capture helpers.");
    }
}
