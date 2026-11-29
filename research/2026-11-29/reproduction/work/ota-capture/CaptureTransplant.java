import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.dexbacked.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import com.android.tools.smali.dexlib2.writer.pool.*;

public class CaptureTransplant {
    static int parserHooks, guards;
    static ClassDef patch(ClassDef original) {
        List<Method> methods = new ArrayList<>();
        for (Method method : original.getMethods()) {
            MethodImplementation body = method.getImplementation();
            if (original.getType().equals("Lcom/niu/cloud/utils/http/z;") && method.getName().equals("g") &&
                method.getParameterTypes().toString().equals("[Ljava/lang/String;, Ljava/lang/String;]")) {
                MutableMethodImplementation changed = new MutableMethodImplementation(body);
                int first = changed.getRegisterCount() - 3;
                if (first + 2 > 15) throw new IllegalStateException("Unexpected parser register layout");
                changed.addInstruction(0, new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, first+1, first+2, 0, 0, 0,
                    new ImmutableMethodReference("Lniu/patch/v5/PatchHooks;", "responseForParser",
                        Arrays.asList("Ljava/lang/String;", "Ljava/lang/String;"), "Ljava/lang/String;")));
                changed.addInstruction(1, new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, first+1));
                body = changed; parserHooks++;
            }
            if (original.getType().equals("Lcom/niu/cloud/modules/skate/SkateOtaActivity;")) {
                String signature = method.getName() + method.getParameterTypes();
                if (Arrays.asList(
                    "w2[Lcom/niu/cloud/modules/skate/util/f;]",
                    "x2[Lcom/niu/blesdk/ble/b;, Lcom/niu/cloud/modules/skate/util/f;, J]",
                    "y2[Lcom/niu/cloud/modules/skate/util/f;, Z]").contains(signature)) {
                    if (!method.getReturnType().equals("V")) throw new IllegalStateException("Unexpected OTA return type");
                    body = new ImmutableMethodImplementation(body.getRegisterCount(),
                        Collections.singletonList(new ImmutableInstruction10x(Opcode.RETURN_VOID)), Collections.emptyList(), Collections.emptyList());
                    guards++;
                }
            }
            methods.add(new ImmutableMethod(method.getDefiningClass(), method.getName(), method.getParameters(),
                method.getReturnType(), method.getAccessFlags(), method.getAnnotations(), method.getHiddenApiRestrictions(), body));
        }
        return new ImmutableClassDef(original.getType(), original.getAccessFlags(), original.getSuperclass(),
            original.getInterfaces(), original.getSourceFile(), original.getAnnotations(), original.getFields(), methods);
    }
    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[2]); Files.createDirectories(out);
        try (ZipFile zip = new ZipFile(args[0])) {
            DexBackedDexFile additions = new DexBackedDexFile(null, Files.readAllBytes(Path.of(args[1])));
            int removed = 0;
            for (String name : new String[]{"classes2.dex", "classes5.dex"}) {
                DexBackedDexFile dex = new DexBackedDexFile(null, zip.getInputStream(zip.getEntry(name)).readAllBytes());
                List<ClassDef> classes = new ArrayList<>();
                for (ClassDef cls : dex.getClasses()) {
                    if (cls.getType().startsWith("Lniu/patch/v5/")) { removed++; continue; }
                    classes.add(patch(cls));
                }
                if (name.equals("classes2.dex")) classes.addAll(additions.getClasses());
                DexPool.writeTo(out.resolve(name).toString(), new ImmutableDexFile(dex.getOpcodes(), classes));
            }
            if (removed < 6 || parserHooks != 1 || guards != 3)
                throw new IllegalStateException("Patch matches: removed="+removed+" parser="+parserHooks+" guards="+guards);
            System.out.println("PASS: replaced helper classes; one decoded-response hook; three scooter download/OTA entry points disabled.");
        }
    }
}
