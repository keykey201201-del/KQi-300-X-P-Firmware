import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import com.reandroid.arsc.chunk.xml.*;
public class CaptureManifest {
    public static void main(String[] args) throws Exception {
        AndroidManifestBlock manifest = new AndroidManifestBlock();
        try (ZipFile zip = new ZipFile(args[0]); InputStream in = zip.getInputStream(zip.getEntry("AndroidManifest.xml"))) { manifest.readBytes(in); }
        if (!"com.niu.lxckb9p".equals(manifest.getPackageName())) throw new IllegalStateException("Unexpected package");
        manifest.setApplicationLabel("NIU OTA Capture");
        manifest.getMainActivity().getOrCreateAndroidAttribute("label", android.R.attr.label).setValueAsString("NIU OTA Capture");
        manifest.getApplicationElement().getOrCreateAndroidAttribute("debuggable", android.R.attr.debuggable).setValueAsBoolean(false);
        ResXmlElement activity = manifest.getOrCreateActivity("niu.patch.v5.ManualUpdateActivity", false);
        activity.getOrCreateAndroidAttribute("label", android.R.attr.label).setValueAsString("NIU OTA Capture");
        activity.getOrCreateAndroidAttribute("exported", android.R.attr.exported).setValueAsBoolean(false);
        manifest.refresh(); Files.write(Path.of(args[1]), manifest.getBytes());
        System.out.println("PASS: package retained; capture label; private capture activity; debugging disabled.");
    }
}
