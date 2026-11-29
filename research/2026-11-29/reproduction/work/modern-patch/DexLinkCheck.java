import java.util.*;
import java.util.zip.*;
import com.android.tools.smali.dexlib2.dexbacked.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;

/** Checks provided OkHttp/Okio symbols against the actual APK, not compile jars. */
public class DexLinkCheck {
    static Map<String,ClassDef> classes=new HashMap<>();
    static boolean foundMethod(String type, MethodReference reference, Set<String> visited) {
        if(type==null || !visited.add(type))return false;
        if(type.startsWith("Landroid/"))return true; // Inherited framework methods checked by javac against android.jar.
        ClassDef c=classes.get(type);if(c==null)return false;
        for(Method m:c.getMethods())if(m.getName().equals(reference.getName()) &&
            m.getParameterTypes().equals(reference.getParameterTypes()) && m.getReturnType().equals(reference.getReturnType()))return true;
        if(foundMethod(c.getSuperclass(),reference,visited))return true;
        for(String i:c.getInterfaces())if(foundMethod(i,reference,visited))return true;
        return false;
    }
    static boolean foundField(String type, FieldReference reference, Set<String> visited) {
        if(type==null || !visited.add(type))return false;
        ClassDef c=classes.get(type);if(c==null)return false;
        for(Field f:c.getFields())if(f.getName().equals(reference.getName()) && f.getType().equals(reference.getType()))return true;
        if(foundField(c.getSuperclass(),reference,visited))return true;
        for(String i:c.getInterfaces())if(foundField(i,reference,visited))return true;
        return false;
    }
    public static void main(String[]args)throws Exception {
        try(ZipFile zip=new ZipFile(args[0])) {
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement();if(!e.getName().matches("classes[0-9]*\\.dex"))continue;
                DexBackedDexFile dex=new DexBackedDexFile(null,zip.getInputStream(e).readAllBytes());
                for(ClassDef c:dex.getClasses()) {
                    if(classes.put(c.getType(),c)!=null)throw new AssertionError("Duplicate class "+c.getType());
                }
            }
            int checked=0;
            for(ClassDef c:classes.values())if(c.getType().startsWith("Lniu/patch/v5/"))for(Method m:c.getMethods()) {
                if(m.getImplementation()==null)continue;
                for(Instruction instruction:m.getImplementation().getInstructions())if(instruction instanceof ReferenceInstruction) {
                    Reference r=((ReferenceInstruction)instruction).getReference();
                    if(r instanceof MethodReference) {
                        MethodReference ref=(MethodReference)r;
                        if(ref.getDefiningClass().startsWith("Lokhttp3/") || ref.getDefiningClass().startsWith("Lokio/") || ref.getDefiningClass().startsWith("Lniu/patch/v5/")) {
                            if(!foundMethod(ref.getDefiningClass(),ref,new HashSet<>()))throw new AssertionError("Unresolved "+ref);
                            checked++;
                        }
                    } else if(r instanceof FieldReference) {
                        FieldReference ref=(FieldReference)r;
                        if(ref.getDefiningClass().startsWith("Lokhttp3/") || ref.getDefiningClass().startsWith("Lokio/") || ref.getDefiningClass().startsWith("Lniu/patch/v5/")) {
                            if(!foundField(ref.getDefiningClass(),ref,new HashSet<>()))throw new AssertionError("Unresolved "+ref);
                            checked++;
                        }
                    }
                }
            }
            System.out.println("PASS: "+checked+" helper method/field references resolved against APK classes; no duplicate classes.");
        }
    }
}
